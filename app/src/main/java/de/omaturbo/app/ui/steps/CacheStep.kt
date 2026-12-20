package de.omaturbo.app.ui.steps

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.storage.StorageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import de.omaturbo.app.CleanupViewModel
import de.omaturbo.app.data.Permissions
import de.omaturbo.app.data.SettingsLinks
import de.omaturbo.app.ui.StepNav
import de.omaturbo.app.ui.components.BigButton
import de.omaturbo.app.ui.components.BigOutlinedButton
import de.omaturbo.app.ui.components.InfoCard
import de.omaturbo.app.ui.components.StepScaffold
import de.omaturbo.app.ui.components.Tone
import de.omaturbo.core.GermanFormat

@Composable
fun CacheStep(vm: CleanupViewModel, nav: StepNav) {
    val context = LocalContext.current
    var allFiles by remember { mutableStateOf(Permissions.hasAllFilesAccess()) }
    var dialogMissing by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allFiles = Permissions.hasAllFilesAccess() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        vm.afterCacheDialog(r.resultCode == Activity.RESULT_OK)
    }

    StepScaffold(
        stepNumber = nav.number, stepCount = nav.count, title = nav.title,
        onBack = nav.onBack, onSkip = nav.onNext, onNext = nav.onNext,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "Apps speichern Zwischendaten (Cache), damit sie schneller laden. Das Löschen schadet nicht: " +
                    "Die Apps legen den Cache bei Bedarf neu an. Android leert ihn außerdem selbst, wenn der Speicher knapp wird.",
                style = MaterialTheme.typography.bodyLarge,
            )

            vm.cacheFreedBytes?.let { freed ->
                InfoCard(
                    tone = Tone.SUCCESS,
                    text = if (freed > 0) "Gemessen: ${GermanFormat.bytes(freed)} sind frei geworden."
                    else "Der freie Speicher hat sich nicht messbar verändert – es war wohl kaum Cache vorhanden.",
                )
            }

            if (allFiles && !dialogMissing) {
                BigButton("Cache aller Apps leeren", onClick = {
                    vm.beforeCacheDialog()
                    try {
                        launcher.launch(Intent(StorageManager.ACTION_CLEAR_APP_CACHE))
                    } catch (_: ActivityNotFoundException) {
                        dialogMissing = true
                    } catch (_: SecurityException) {
                        dialogMissing = true
                    }
                })
                Text("Android zeigt dazu einen eigenen Dialog. Dort bestätigen.", style = MaterialTheme.typography.bodyMedium)
            } else if (!allFiles) {
                InfoCard(
                    tone = Tone.WARNING,
                    text = "Den Cache-Dialog von Android dürfen nur Apps mit „Zugriff auf alle Dateien“ öffnen. " +
                        "Du kannst ihn erlauben – oder die Speicher-Einstellungen nutzen.",
                ) {
                    BigOutlinedButton("Zugriff erlauben", onClick = { SettingsLinks.allFilesAccess(context) })
                }
            } else {
                InfoCard(
                    tone = Tone.WARNING,
                    text = "Dein Handy hat den Cache-Dialog von Android nicht. Bitte nutze die Speicher-Einstellungen.",
                )
            }

            BigOutlinedButton("Speicher-Einstellungen öffnen", onClick = { SettingsLinks.storage(context) })
            Text(
                "Dort siehst du, was den Speicher belegt. Für eine einzelne App: „Apps“ → App antippen → " +
                    "„Speicher“ → „Cache leeren“.",
                style = MaterialTheme.typography.bodyMedium,
            )
            InfoCard(
                text = "Ehrlich gesagt: Den inneren Cache fremder Apps darf keine App selbst leeren – das erlaubt Android nicht. " +
                    "Der Dialog oben leert den Teil, den Android freigibt.",
            )
        }
    }
}
