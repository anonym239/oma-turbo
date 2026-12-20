package de.omaturbo.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.omaturbo.app.CleanupViewModel
import de.omaturbo.app.ui.components.BigButton
import de.omaturbo.app.ui.components.InfoCard
import de.omaturbo.app.ui.components.Tone
import de.omaturbo.core.GermanFormat

@Composable
fun ResultScreen(vm: CleanupViewModel) {
    BackHandler { vm.goHome() }
    val measured = remember { vm.measuredFreedBytes() }

    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("Fertig!", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)

            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Wirklich frei geworden", style = MaterialTheme.typography.titleLarge)
                    Text(GermanFormat.bytes(maxOf(measured, 0L)), style = MaterialTheme.typography.displaySmall)
                    Text(
                        "Gemessen: freier Speicher jetzt im Vergleich zum Start des Aufräumens.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (measured <= 0) {
                        Text(
                            "Der freie Speicher ist nicht gestiegen. Das ist normal, wenn alles im Papierkorb liegt " +
                                "oder andere Apps in der Zwischenzeit Daten gespeichert haben.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            if (vm.trashedCount > 0) {
                InfoCard(
                    title = "Im Papierkorb: ${GermanFormat.count(vm.trashedCount, "Datei", "Dateien")} (${GermanFormat.bytes(vm.trashedBytes)})",
                    text = "Dieser Platz wird erst frei, wenn der Papierkorb geleert wird: automatisch nach 30 Tagen " +
                        "oder sofort in der Galerie-App unter „Papierkorb“. Bis dahin kannst du alles wiederherstellen.",
                )
            }
            if (vm.deletedCount > 0) {
                InfoCard(
                    tone = Tone.SUCCESS,
                    title = "Endgültig gelöscht: ${GermanFormat.count(vm.deletedCount, "Datei", "Dateien")}",
                    text = "Zusammen ${GermanFormat.bytes(vm.deletedBytes)} (zum Beispiel alte APK-Dateien).",
                )
            }
            if (vm.uninstalledApps.isNotEmpty()) {
                InfoCard(
                    tone = Tone.SUCCESS,
                    title = "Deinstalliert: ${GermanFormat.count(vm.uninstalledApps.size, "App", "Apps")}",
                    text = vm.uninstalledApps.joinToString(", "),
                )
            }
            if (vm.cacheDialogConfirmed) {
                InfoCard(tone = Tone.SUCCESS, text = "Der Cache der Apps wurde geleert.")
            }
            if (vm.trashedCount == 0 && vm.deletedCount == 0 && vm.uninstalledApps.isEmpty() && !vm.cacheDialogConfirmed) {
                InfoCard(text = "Diesmal wurde nichts gelöscht. Das ist völlig in Ordnung.")
            }

            Text(
                "Jetzt frei: ${GermanFormat.bytes(vm.storage.freeBytes)} von ${GermanFormat.bytes(vm.storage.totalBytes)}",
                style = MaterialTheme.typography.titleLarge,
            )
            BigButton("Zur Startseite", onClick = vm::goHome)
        }
    }
}
