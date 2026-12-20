package de.omaturbo.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import de.omaturbo.app.CleanupViewModel
import de.omaturbo.app.ThemeMode
import de.omaturbo.app.ui.components.BigOutlinedButton
import de.omaturbo.core.GermanFormat

@Composable
fun HomeScreen(vm: CleanupViewModel) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshStats() }
    val storage = vm.storage
    val ram = vm.ram

    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text("Turbo", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
            Text("Dein Handy aufräumen – Schritt für Schritt.", style = MaterialTheme.typography.bodyLarge)

            val usedFraction = if (storage.totalBytes > 0) 1f - storage.freeBytes.toFloat() / storage.totalBytes else 0f
            StatCard(
                title = "Freier Speicher",
                value = GermanFormat.bytes(storage.freeBytes),
                detail = "von ${GermanFormat.bytes(storage.totalBytes)} sind noch frei",
                usedFraction = usedFraction,
                warning = if (usedFraction > 0.9f) "Der Speicher ist fast voll. Aufräumen lohnt sich!" else null,
            )
            val ramUsed = if (ram.totalBytes > 0) 1f - ram.availableBytes.toFloat() / ram.totalBytes else 0f
            StatCard(
                title = "Arbeitsspeicher (RAM)",
                value = GermanFormat.bytes(ram.availableBytes),
                detail = "von ${GermanFormat.bytes(ram.totalBytes)} sind gerade frei",
                usedFraction = ramUsed,
                note = "Android verwaltet den Arbeitsspeicher selbst. Turbo „leert“ ihn absichtlich nicht – " +
                    "das würde das Handy nur langsamer machen.",
            )

            Button(
                onClick = vm::startWizard,
                modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
                shape = RoundedCornerShape(28.dp),
            ) {
                Text("Handy aufräumen", style = MaterialTheme.typography.headlineSmall)
            }

            Text(
                "Turbo löscht nichts ohne deine Bestätigung. Fotos und Videos kommen in den Papierkorb " +
                    "und können 30 Tage lang wiederhergestellt werden. Turbo hat keinen Internetzugang.",
                style = MaterialTheme.typography.bodyMedium,
            )

            val next = when (vm.themeMode) {
                ThemeMode.SYSTEM -> ThemeMode.LIGHT
                ThemeMode.LIGHT -> ThemeMode.DARK
                ThemeMode.DARK -> ThemeMode.SYSTEM
            }
            val label = when (vm.themeMode) {
                ThemeMode.SYSTEM -> "Design: wie das Handy"
                ThemeMode.LIGHT -> "Design: hell"
                ThemeMode.DARK -> "Design: dunkel"
            }
            BigOutlinedButton(label, onClick = { vm.setTheme(next) })
            Spacer(Modifier.size(8.dp))
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    detail: String,
    usedFraction: Float,
    warning: String? = null,
    note: String? = null,
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, style = MaterialTheme.typography.displaySmall)
            }
            Text(detail, style = MaterialTheme.typography.bodyLarge)
            LinearProgressIndicator(
                progress = { usedFraction.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 14.dp),
                color = if (warning != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
            if (warning != null) Text(warning, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
            if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
