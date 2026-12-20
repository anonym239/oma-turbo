package de.omaturbo.app

import android.app.Application
import android.content.Context
import android.content.IntentSender
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.omaturbo.app.data.AppInfo
import de.omaturbo.app.data.AppUsageRepository
import de.omaturbo.app.data.DeviceStats
import de.omaturbo.app.data.MediaItem
import de.omaturbo.app.data.MediaRepository
import de.omaturbo.app.data.PhotoScanner
import de.omaturbo.core.DuplicateFinder
import de.omaturbo.core.DuplicateGroup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Home : Screen
    data class Wizard(val index: Int) : Screen
    data object Result : Screen
}

enum class Step(val title: String) {
    DUPLICATES("Doppelte Fotos"),
    VIDEOS("Große Videos"),
    SCREENSHOTS("Bildschirmfotos"),
    DOWNLOADS("Alte Downloads und APK-Dateien"),
    CACHE("Zwischenspeicher (Cache)"),
    CHROME("Chrome: Tabs schließen"),
    APPS("Selten genutzte Apps"),
    TIP_BATTERY("Tipp: Akku und Autostart"),
    TIP_ANIMATIONS("Tipp: Animationen verringern"),
    TIP_UPDATES("Tipp: System-Updates"),
    TIP_RESTART("Tipp: Ab und zu neu starten"),
}

sealed interface Load<out T> {
    data object Idle : Load<Nothing>
    data object Loading : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
    data class Failed(val message: String) : Load<Nothing>
}

sealed interface DupState {
    data object Idle : DupState
    data class Scanning(val phase: String, val done: Int, val total: Int) : DupState
    data class Done(val groups: List<DuplicateGroup>, val photos: Map<Long, MediaItem>, val scanned: Int) : DupState
    data class Failed(val message: String) : DupState
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** A list of files to review, with the user's selection. */
class ReviewList {
    var state by mutableStateOf<Load<List<MediaItem>>>(Load.Idle)
    var selection by mutableStateOf(setOf<Long>())

    val items: List<MediaItem> get() = (state as? Load.Ready)?.value.orEmpty()
    val selectedItems: List<MediaItem> get() = items.filter { it.id in selection }

    fun toggle(id: Long) { selection = if (id in selection) selection - id else selection + id }
    fun selectAll() { selection = items.map { it.id }.toSet() }
    fun clear() { selection = emptySet() }
    fun remove(ids: Set<Long>) {
        (state as? Load.Ready)?.let { state = Load.Ready(it.value.filterNot { m -> m.id in ids }) }
        selection = selection - ids
    }
}

class CleanupViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx: Context get() = getApplication()
    private val prefs = app.getSharedPreferences("turbo", Context.MODE_PRIVATE)
    val media = MediaRepository(app)
    private val scanner = PhotoScanner(app, media)
    val apps = AppUsageRepository(app)

    var screen by mutableStateOf<Screen>(Screen.Home)
        private set

    var themeMode by mutableStateOf(
        runCatching { ThemeMode.valueOf(prefs.getString("theme", "SYSTEM")!!) }.getOrDefault(ThemeMode.SYSTEM),
    )
        private set

    fun setTheme(mode: ThemeMode) {
        themeMode = mode
        prefs.edit { putString("theme", mode.name) }
    }

    // ---- Start page numbers (all measured) ----
    var storage by mutableStateOf(DeviceStats.storage(app))
        private set
    var ram by mutableStateOf(DeviceStats.ram(app))
        private set

    fun refreshStats() {
        storage = DeviceStats.storage(ctx)
        ram = DeviceStats.ram(ctx)
    }

    // ---- What happened in this cleanup ----
    private var freeAtStart = 0L
    var trashedBytes by mutableLongStateOf(0L)
        private set
    var trashedCount by mutableIntStateOf(0)
        private set
    var deletedBytes by mutableLongStateOf(0L)
        private set
    var deletedCount by mutableIntStateOf(0)
        private set
    val uninstalledApps = mutableStateListOf<String>()
    var cacheDialogConfirmed by mutableStateOf(false)
        private set

    /** Change of the real free space since the cleanup started (StatFs). Can be negative. */
    fun measuredFreedBytes(): Long = DeviceStats.freeBytes() - freeAtStart

    // ---- Navigation ----
    fun startWizard() {
        freeAtStart = DeviceStats.freeBytes()
        trashedBytes = 0; trashedCount = 0; deletedBytes = 0; deletedCount = 0
        uninstalledApps.clear()
        cacheDialogConfirmed = false
        dupState = DupState.Idle; dupSelection = emptySet()
        videos.state = Load.Idle; screenshots.state = Load.Idle; downloads.state = Load.Idle
        videos.clear(); screenshots.clear(); downloads.clear()
        appsState = Load.Idle
        screen = Screen.Wizard(0)
    }

    fun next() {
        val s = screen as? Screen.Wizard ?: return
        screen = if (s.index + 1 < Step.entries.size) Screen.Wizard(s.index + 1) else {
            refreshStats()
            Screen.Result
        }
    }

    fun back() {
        screen = when (val s = screen) {
            is Screen.Wizard -> if (s.index == 0) Screen.Home else Screen.Wizard(s.index - 1)
            else -> Screen.Home
        }
        if (screen == Screen.Home) refreshStats()
    }

    fun goHome() {
        scanJob?.cancel()
        refreshStats()
        screen = Screen.Home
    }

    // ---- 1. Duplicate photos ----
    var dupState by mutableStateOf<DupState>(DupState.Idle)
        private set
    var dupSelection by mutableStateOf(setOf<Long>())
        private set
    private var scanJob: Job? = null

    fun scanDuplicates() {
        if (dupState is DupState.Scanning) return
        dupState = DupState.Scanning("Fotos werden gesucht", 0, 0)
        scanJob = viewModelScope.launch {
            try {
                val r = scanner.scan { phase, done, total ->
                    viewModelScope.launch(Dispatchers.Main) {
                        if (dupState is DupState.Scanning) dupState = DupState.Scanning(phase, done, total)
                    }
                }
                dupState = DupState.Done(r.groups, r.photosById, r.scannedCount)
                dupSelection = r.groups.flatMap { it.preselectedIds }.toSet()
            } catch (e: CancellationException) {
                dupState = DupState.Idle
                throw e
            } catch (e: Exception) {
                dupState = DupState.Failed(e.message ?: "Unbekannter Fehler")
            }
        }
    }

    /** Only for the screenshot tests: shows example results without scanning. */
    @androidx.annotation.VisibleForTesting
    fun showExampleDuplicates(state: DupState.Done, selection: Set<Long>, wizardIndex: Int) {
        dupState = state
        dupSelection = selection
        screen = Screen.Wizard(wizardIndex)
    }

    @androidx.annotation.VisibleForTesting
    fun showScreen(s: Screen) { screen = s }

    fun toggleDuplicate(group: DuplicateGroup, id: Long) {
        if (id == group.keeperId) return // the best photo always stays
        dupSelection = if (id in dupSelection) dupSelection - id else dupSelection + id
    }

    /** The user wants to keep another photo of the group. */
    fun keepInstead(group: DuplicateGroup, id: Long) {
        val done = dupState as? DupState.Done ?: return
        val newGroup = DuplicateFinder.buildGroup(group.items, keeperId = id)
        var sel = dupSelection - id
        if (group.keeperId in newGroup.preselectedIds) sel = sel + group.keeperId // old keeper was an exact copy
        dupSelection = sel
        dupState = done.copy(groups = done.groups.map { if (it.keeperId == group.keeperId && it.items == group.items) newGroup else it })
    }

    fun selectedDuplicates(): List<MediaItem> {
        val done = dupState as? DupState.Done ?: return emptyList()
        return dupSelection.mapNotNull { done.photos[it] }
    }

    // ---- 2.-4. Lists to review ----
    val videos = ReviewList()
    val screenshots = ReviewList()
    val downloads = ReviewList()
    /** For APK files: name of the app inside and whether it is installed. */
    var apkInfo by mutableStateOf<Map<Long, Pair<String?, Boolean>>>(emptyMap())
        private set

    fun loadVideos() = load(videos) { media.largeVideos() }
    fun loadScreenshots() = load(screenshots) { media.screenshots() }
    fun loadDownloads() = load(downloads) {
        val list = media.oldDownloadsAndApks()
        apkInfo = list.filter { it.isApk && it.path != null }.associate { it.id to apps.describeApk(it.path!!) }
        list
    }

    private fun load(list: ReviewList, block: suspend () -> List<MediaItem>) {
        if (list.state is Load.Loading) return
        list.state = Load.Loading
        viewModelScope.launch {
            list.state = try {
                Load.Ready(withContext(Dispatchers.IO) { block() })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Load.Failed(e.message ?: "Unbekannter Fehler")
            }
        }
    }

    // ---- Trash (Android asks for confirmation itself) ----
    private var pendingTrash: List<MediaItem> = emptyList()

    fun trashRequest(items: List<MediaItem>): IntentSender? {
        val trashable = items.filter { it.canBeTrashed }
        if (trashable.isEmpty()) return null
        return runCatching { media.trashRequest(trashable) }.getOrNull()?.also { pendingTrash = trashable }
    }

    fun onTrashResult(confirmed: Boolean) {
        val items = pendingTrash
        pendingTrash = emptyList()
        if (!confirmed || items.isEmpty()) return
        trashedBytes += items.sumOf { it.sizeBytes }
        trashedCount += items.size
        removeEverywhere(items.map { it.id }.toSet())
    }

    /** For files Android has no trash for. Called only after the user confirmed a warning. */
    fun deletePermanently(items: List<MediaItem>) {
        val others = items.filterNot { it.canBeTrashed }
        if (others.isEmpty()) return
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) { media.deletePermanently(others) }
            val gone = withContext(Dispatchers.IO) {
                others.filter { m -> m.path?.let { !java.io.File(it).exists() } ?: false }
            }
            deletedBytes += freed
            deletedCount += gone.size
            removeEverywhere(gone.map { it.id }.toSet())
        }
    }

    private fun removeEverywhere(ids: Set<Long>) {
        videos.remove(ids); screenshots.remove(ids); downloads.remove(ids)
        val done = dupState as? DupState.Done
        if (done != null) {
            val groups = done.groups.mapNotNull { g ->
                val rest = g.items.filterNot { it.id in ids }
                if (rest.size < 2) null else if (rest.size == g.items.size) g else DuplicateFinder.buildGroup(rest, g.keeperId.takeIf { k -> rest.any { it.id == k } })
            }
            dupState = done.copy(groups = groups)
        }
        dupSelection = dupSelection - ids
    }

    // ---- 5. Cache ----
    var cacheFreedBytes by mutableStateOf<Long?>(null)
        private set
    private var freeBeforeCache = 0L

    fun beforeCacheDialog() { freeBeforeCache = DeviceStats.freeBytes() }
    fun afterCacheDialog(confirmed: Boolean) {
        if (confirmed) cacheDialogConfirmed = true
        cacheFreedBytes = DeviceStats.freeBytes() - freeBeforeCache
    }

    // ---- 7. Rarely used apps ----
    var appsState by mutableStateOf<Load<List<AppInfo>>>(Load.Idle)
        private set
    private var pendingUninstall: AppInfo? = null

    fun loadApps() {
        if (appsState is Load.Loading) return
        appsState = Load.Loading
        viewModelScope.launch {
            appsState = try {
                Load.Ready(withContext(Dispatchers.IO) { apps.rarelyUsedApps() })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Load.Failed(e.message ?: "Unbekannter Fehler")
            }
        }
    }

    fun beforeUninstall(app: AppInfo) { pendingUninstall = app }

    fun afterUninstall() {
        val app = pendingUninstall ?: return
        pendingUninstall = null
        if (!apps.isInstalled(app.packageName)) {
            uninstalledApps += app.label
            (appsState as? Load.Ready)?.let { s -> appsState = Load.Ready(s.value.filterNot { it.packageName == app.packageName }) }
        }
    }
}
