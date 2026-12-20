package de.omaturbo.app.ui.steps

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import de.omaturbo.app.CleanupViewModel
import de.omaturbo.app.Load
import de.omaturbo.app.ReviewList
import de.omaturbo.app.data.MediaItem
import de.omaturbo.app.data.MediaKind
import de.omaturbo.app.data.Permissions
import de.omaturbo.app.data.SettingsLinks
import de.omaturbo.app.ui.MediaPermissionGate
import de.omaturbo.app.ui.StepNav
import de.omaturbo.app.ui.components.BigButton
import de.omaturbo.app.ui.components.BigTextButton
import de.omaturbo.app.ui.components.ConfirmDialog
import de.omaturbo.app.ui.components.InfoCard
import de.omaturbo.app.ui.components.LoadingBox
import de.omaturbo.app.ui.components.MediaThumb
import de.omaturbo.app.ui.components.PermissionCard
import de.omaturbo.app.ui.components.StepScaffold
import de.omaturbo.app.ui.components.Tone
import de.omaturbo.app.ui.rememberTrashLauncher
import de.omaturbo.core.GermanFormat

@Composable
fun VideosStep(vm: CleanupViewModel, nav: StepNav) {
    ReviewStep(
        vm = vm, nav = nav, list = vm.videos,
        intro = "Diese Videos sind größer als 50 MB. Schau sie dir an und wähle nur die aus, die du nicht mehr brauchst. " +
            "Es ist nichts vorausgewählt.",
        empty = "Keine großen Videos gefunden.",
        noun = "Video" to "Videos",
        load = vm::loadVideos,
        gate = { MediaPermissionGate(it) },
    )
}

@Composable
fun ScreenshotsStep(vm: CleanupViewModel, nav: StepNav) {
    ReviewStep(
        vm = vm, nav = nav, list = vm.screenshots,
        intro = "Bildschirmfotos sind Fotos vom Bildschirm, zum Beispiel von Nachrichten oder Webseiten. " +
            "Oft braucht man sie später nicht mehr. Die ältesten stehen oben. Es ist nichts vorausgewählt.",
        empty = "Keine Bildschirmfotos gefunden.",
        noun = "Bildschirmfoto" to "Bildschirmfotos",
        load = vm::loadScreenshots,
        gate = { MediaPermissionGate(it) },
    )
}

@Composable
fun DownloadsStep(vm: CleanupViewModel, nav: StepNav) {
    ReviewStep(
        vm = vm, nav = nav, list = vm.downloads,
        intro = "Hier stehen APK-Dateien (Installationsdateien für Apps) und Dateien im Ordner „Download“, " +
            "die älter als 3 Monate sind. Es ist nichts vorausgewählt.",
        empty = "Keine alten Downloads und keine APK-Dateien gefunden.",
        noun = "Datei" to "Dateien",
        load = vm::loadDownloads,
        gate = { AllFilesGate(it) },
    )
}

@Composable
private fun ReviewStep(
    vm: CleanupViewModel,
    nav: StepNav,
    list: ReviewList,
    intro: String,
    empty: String,
    noun: Pair<String, String>,
    load: () -> Unit,
    gate: @Composable (@Composable () -> Unit) -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val trash = rememberTrashLauncher(vm) { ok -> if (ok) message = "Erledigt: Die Dateien liegen jetzt im Papierkorb." }
    val selected = list.selectedItems

    StepScaffold(
        stepNumber = nav.number, stepCount = nav.count, title = nav.title,
        onBack = nav.onBack, onSkip = nav.onNext,
        onNext = { if (selected.isNotEmpty()) confirm = true else nav.onNext() },
    ) {
        gate {
            LaunchedEffect(Unit) { if (list.state is Load.Idle) load() }
            when (val s = list.state) {
                Load.Idle, Load.Loading -> LoadingBox("Turbo sucht …")
                is Load.Failed -> InfoCard(tone = Tone.WARNING, text = "Das hat nicht geklappt: ${s.message}") {
                    BigButton("Noch einmal versuchen", onClick = load)
                }
                is Load.Ready -> ItemList(vm, list, s.value, intro, empty, noun, message)
            }
        }
    }

    if (confirm) {
        val toTrash = selected.filter { it.canBeTrashed }
        val permanent = selected.filterNot { it.canBeTrashed }
        val text = buildString {
            if (toTrash.isNotEmpty()) {
                append("${GermanFormat.count(toTrash.size, "Datei kommt", "Dateien kommen")} in den Papierkorb ")
                append("(${GermanFormat.bytes(toTrash.sumOf { it.sizeBytes })}). Android fragt gleich noch einmal nach. ")
                append("Du kannst sie 30 Tage lang wiederherstellen.")
            }
            if (permanent.isNotEmpty()) {
                if (isNotEmpty()) append("\n\n")
                append("Achtung: ${GermanFormat.count(permanent.size, "Datei wird", "Dateien werden")} ")
                append("(${GermanFormat.bytes(permanent.sumOf { it.sizeBytes })}) endgültig gelöscht, ")
                append("weil Android für solche Dateien (z. B. APK- oder PDF-Dateien) keinen Papierkorb hat.")
            }
        }
        ConfirmDialog(
            title = if (permanent.isEmpty()) "In den Papierkorb legen?" else "Wirklich löschen?",
            text = text,
            confirmText = if (permanent.isEmpty()) "Ja, in den Papierkorb" else "Ja, löschen",
            dismissText = "Nein, nichts löschen",
            onConfirm = {
                confirm = false
                message = null
                if (permanent.isNotEmpty()) {
                    vm.deletePermanently(permanent)
                    message = "Erledigt: ${GermanFormat.count(permanent.size, "Datei wurde", "Dateien wurden")} gelöscht."
                }
                if (toTrash.isNotEmpty()) trash(toTrash)
            },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
private fun ItemList(
    vm: CleanupViewModel,
    list: ReviewList,
    items: List<MediaItem>,
    intro: String,
    empty: String,
    noun: Pair<String, String>,
    message: String?,
) {
    val context = LocalContext.current
    if (items.isEmpty()) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            message?.let { InfoCard(tone = Tone.SUCCESS, text = it) }
            InfoCard(tone = Tone.SUCCESS, text = empty)
        }
        return
    }
    val selected = list.selectedItems
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (message != null) item { InfoCard(tone = Tone.SUCCESS, text = message) }
        item {
            InfoCard(
                title = "${GermanFormat.count(items.size, noun.first, noun.second)} " +
                    "(${GermanFormat.bytes(items.sumOf { it.sizeBytes })})",
                text = intro + "\n\nAusgewählt: ${selected.size} (${GermanFormat.bytes(selected.sumOf { it.sizeBytes })})",
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigTextButton("Alle auswählen", onClick = list::selectAll)
                    BigTextButton("Keine", onClick = list::clear)
                }
            }
        }
        items(items, key = { it.id }) { item ->
            ItemRow(
                item = item,
                selected = item.id in list.selection,
                apk = vm.apkInfo[item.id],
                onToggle = { list.toggle(item.id) },
                onOpen = { open(context, item) },
            )
        }
    }
}

@Composable
private fun ItemRow(
    item: MediaItem,
    selected: Boolean,
    apk: Pair<String?, Boolean>?,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        border = if (selected) BorderStroke(5.dp, MaterialTheme.colorScheme.error) else null,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item.kind == MediaKind.IMAGE || item.kind == MediaKind.VIDEO) {
                MediaThumb(item.uri, Modifier.size(110.dp), contentDescription = item.name)
            } else {
                FileBadge(item)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(GermanFormat.bytes(item.sizeBytes), style = MaterialTheme.typography.titleLarge)
                Text(item.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                val date = item.dateTakenMillis.takeIf { it > 0 } ?: item.dateModifiedMillis
                if (date > 0) {
                    val days = (System.currentTimeMillis() - date) / 86_400_000L
                    Text(GermanFormat.daysAgo(days).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium)
                }
                if (item.durationMs > 0) Text("Länge: ${item.durationMs / 60000} Min. ${item.durationMs / 1000 % 60} Sek.", style = MaterialTheme.typography.bodyMedium)
                if (apk != null) {
                    val (label, installed) = apk
                    val name = label?.let { "„$it“" } ?: "eine App"
                    Text(
                        if (installed) "Installationsdatei für $name. Die App ist schon installiert – die Datei wird nicht mehr gebraucht."
                        else "Installationsdatei für $name.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (item.kind == MediaKind.IMAGE || item.kind == MediaKind.VIDEO) {
                    BigTextButton("Ansehen", onClick = onOpen)
                }
            }
            Checkbox(checked = selected, onCheckedChange = { onToggle() }, modifier = Modifier.size(56.dp))
        }
    }
}

@Composable
private fun FileBadge(item: MediaItem) {
    val ext = item.name.substringAfterLast('.', "").uppercase().take(4).ifBlank { "DATEI" }
    Box(
        Modifier.size(110.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(ext, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, textAlign = TextAlign.Center)
    }
}

private fun open(context: Context, item: MediaItem) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(item.uri, item.mimeType.ifBlank { if (item.kind == MediaKind.VIDEO) "video/*" else "image/*" })
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}

/** Explains "Zugriff auf alle Dateien" and shows [content] only once it is granted. */
@Composable
fun AllFilesGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(Permissions.hasAllFilesAccess()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = Permissions.hasAllFilesAccess() }
    if (granted) {
        content()
    } else {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PermissionCard(
                title = "Zugriff auf alle Dateien",
                explanation = "Alte Downloads und APK-Dateien liegen nicht bei den Fotos. Um sie zu finden, " +
                    "braucht Turbo den „Zugriff auf alle Dateien“. Das ist eine besondere Erlaubnis: " +
                    "Android öffnet dafür die Einstellungen.",
                extra = "Dort den Schalter bei „Turbo“ einschalten und mit der Zurück-Taste wiederkommen. " +
                    "Turbo löscht trotzdem nichts ohne deine Bestätigung. Du kannst die Erlaubnis jederzeit wieder ausschalten.",
                buttonText = "Einstellungen öffnen",
                onClick = { SettingsLinks.allFilesAccess(context) },
            )
            InfoCard(
                tone = Tone.WARNING,
                text = "Ohne diese Erlaubnis kann Turbo diesen Schritt nicht machen – Android erlaubt es nicht. " +
                    "Du kannst ihn einfach überspringen.",
            )
        }
    }
}
