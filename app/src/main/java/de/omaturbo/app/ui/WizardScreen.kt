package de.omaturbo.app.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import de.omaturbo.app.CleanupViewModel
import de.omaturbo.app.Step
import de.omaturbo.app.data.MediaAccess
import de.omaturbo.app.data.MediaItem
import de.omaturbo.app.data.Permissions
import de.omaturbo.app.data.SettingsLinks
import de.omaturbo.app.ui.components.BigOutlinedButton
import de.omaturbo.app.ui.components.InfoCard
import de.omaturbo.app.ui.components.PermissionCard
import de.omaturbo.app.ui.components.Tone
import de.omaturbo.app.ui.steps.AppsStep
import de.omaturbo.app.ui.steps.CacheStep
import de.omaturbo.app.ui.steps.ChromeStep
import de.omaturbo.app.ui.steps.DownloadsStep
import de.omaturbo.app.ui.steps.DuplicatesStep
import de.omaturbo.app.ui.steps.ScreenshotsStep
import de.omaturbo.app.ui.steps.TipAnimationsStep
import de.omaturbo.app.ui.steps.TipBatteryStep
import de.omaturbo.app.ui.steps.TipRestartStep
import de.omaturbo.app.ui.steps.TipUpdatesStep
import de.omaturbo.app.ui.steps.VideosStep

/** What every step needs to draw its frame. */
data class StepNav(
    val number: Int,
    val count: Int,
    val title: String,
    val isLast: Boolean,
    val onBack: () -> Unit,
    val onNext: () -> Unit,
)

@Composable
fun WizardScreen(vm: CleanupViewModel, index: Int) {
    BackHandler { vm.back() }
    val step = Step.entries[index]
    val nav = StepNav(index + 1, Step.entries.size, step.title, index == Step.entries.lastIndex, vm::back, vm::next)
    when (step) {
        Step.DUPLICATES -> DuplicatesStep(vm, nav)
        Step.VIDEOS -> VideosStep(vm, nav)
        Step.SCREENSHOTS -> ScreenshotsStep(vm, nav)
        Step.DOWNLOADS -> DownloadsStep(vm, nav)
        Step.CACHE -> CacheStep(vm, nav)
        Step.CHROME -> ChromeStep(nav)
        Step.APPS -> AppsStep(vm, nav)
        Step.TIP_BATTERY -> TipBatteryStep(nav)
        Step.TIP_ANIMATIONS -> TipAnimationsStep(nav)
        Step.TIP_UPDATES -> TipUpdatesStep(nav)
        Step.TIP_RESTART -> TipRestartStep(nav)
    }
}

/**
 * Launches Android's own "move to trash" dialog.
 * Returns a function that takes the items to trash.
 */
@Composable
fun rememberTrashLauncher(vm: CleanupViewModel, onResult: (Boolean) -> Unit = {}): (List<MediaItem>) -> Unit {
    val callback by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        val ok = r.resultCode == Activity.RESULT_OK
        vm.onTrashResult(ok)
        callback(ok)
    }
    return remember(vm, launcher) {
        { items ->
            val sender = vm.trashRequest(items)
            if (sender != null) launcher.launch(IntentSenderRequest.Builder(sender).build()) else callback(false)
        }
    }
}

/** Shows the photo permission explanation until full access is granted, then [content]. */
@Composable
fun MediaPermissionGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(Permissions.mediaAccess(context)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        access = Permissions.mediaAccess(context)
        asked = true
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { access = Permissions.mediaAccess(context) }

    when (access) {
        MediaAccess.FULL -> content()
        MediaAccess.NONE -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PermissionCard(
                title = "Zugriff auf Fotos und Videos",
                explanation = "Damit Turbo doppelte Fotos, große Videos und Bildschirmfotos finden kann, " +
                    "muss es deine Fotos ansehen dürfen. Die Fotos bleiben auf deinem Handy – " +
                    "Turbo hat gar keinen Internetzugang.",
                extra = "Gleich fragt Android. Bitte „Alle zulassen“ wählen.",
                buttonText = "Zugriff erlauben",
                onClick = { launcher.launch(Permissions.mediaPermissions()) },
            )
            if (asked) {
                InfoCard(
                    tone = Tone.WARNING,
                    text = "Falls Android nicht mehr fragt: In den Einstellungen unter „Berechtigungen“ " +
                        "→ „Fotos und Videos“ → „Immer alle zulassen“ wählen.",
                ) { BigOutlinedButton("Einstellungen öffnen", onClick = { SettingsLinks.appDetails(context) }) }
            }
        }
        MediaAccess.PARTIAL -> InfoCard(
            tone = Tone.WARNING,
            title = "Turbo sieht nur einige Fotos",
            text = "Du hast Turbo nur ausgewählte Fotos gezeigt. So kann es keine doppelten finden. " +
                "Bitte „Alle zulassen“ wählen.",
        ) {
            BigOutlinedButton("Zugriff ändern", onClick = { launcher.launch(Permissions.mediaPermissions()) })
            BigOutlinedButton("Einstellungen öffnen", onClick = { SettingsLinks.appDetails(context) })
        }
    }
}
