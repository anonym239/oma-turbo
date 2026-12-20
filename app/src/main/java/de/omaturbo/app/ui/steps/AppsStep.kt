package de.omaturbo.app.ui.steps

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import de.omaturbo.app.CleanupViewModel
import de.omaturbo.app.Load
import de.omaturbo.app.data.AppInfo
import de.omaturbo.app.data.Permissions
import de.omaturbo.app.data.SettingsLinks
import de.omaturbo.app.ui.StepNav
import de.omaturbo.app.ui.components.BigButton
import de.omaturbo.app.ui.components.DangerButton
import de.omaturbo.app.ui.components.InfoCard
import de.omaturbo.app.ui.components.LoadingBox
import de.omaturbo.app.ui.components.PermissionCard
import de.omaturbo.app.ui.components.StepScaffold
import de.omaturbo.app.ui.components.Tone
import de.omaturbo.core.GermanFormat

@Composable
fun AppsStep(vm: CleanupViewModel, nav: StepNav) {
    val context = LocalContext.current
    var hasAccess by remember { mutableStateOf(Permissions.hasUsageAccess(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { hasAccess = Permissions.hasUsageAccess(context) }
    val uninstall = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { vm.afterUninstall() }

    StepScaffold(
        stepNumber = nav.number, stepCount = nav.count, title = nav.title,
        onBack = nav.onBack, onSkip = nav.onNext, onNext = nav.onNext,
    ) {
        if (!hasAccess) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                PermissionCard(
                    title = "Nutzungsdaten",
                    explanation = "Damit Turbo sehen kann, welche Apps du lange nicht benutzt hast, braucht es den " +
                        "„Nutzungsdatenzugriff“. Turbo sieht dabei nur, WANN eine App zuletzt offen war – " +
                        "nicht, was du darin machst. Die Daten bleiben auf dem Handy.",
                    extra = "Android öffnet dafür die Einstellungen: „Turbo“ antippen, den Schalter einschalten " +
                        "und mit der Zurück-Taste wiederkommen.",
                    buttonText = "Einstellungen öffnen",
                    onClick = { SettingsLinks.usageAccess(context) },
                )
                InfoCard(tone = Tone.WARNING, text = "Ohne diese Erlaubnis kann Turbo diesen Schritt nicht machen. Du kannst ihn überspringen.")
            }
        } else {
            AppList(vm) { app ->
                vm.beforeUninstall(app)
                uninstall.launch(Intent(Intent.ACTION_DELETE, "package:${app.packageName}".toUri()))
            }
        }
    }
}

@Composable
private fun AppList(vm: CleanupViewModel, onUninstall: (AppInfo) -> Unit) {
        LaunchedEffect(Unit) { if (vm.appsState is Load.Idle) vm.loadApps() }
        when (val s = vm.appsState) {
            Load.Idle, Load.Loading -> LoadingBox("Turbo schaut nach …")
            is Load.Failed -> InfoCard(tone = Tone.WARNING, text = "Das hat nicht geklappt: ${s.message}") {
                BigButton("Noch einmal versuchen", onClick = vm::loadApps)
            }
            is Load.Ready -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (vm.uninstalledApps.isNotEmpty()) {
                    item { InfoCard(tone = Tone.SUCCESS, text = "Deinstalliert: ${vm.uninstalledApps.joinToString(", ")}") }
                }
                item {
                    InfoCard(
                        text = if (s.value.isEmpty()) "Keine selten genutzten Apps gefunden." else
                            "Diese Apps hast du seit über einem Monat nicht benutzt. Brauchst du eine nicht mehr, " +
                                "kannst du sie entfernen. Android fragt vorher noch einmal nach.",
                    )
                }
                if (s.value.isNotEmpty()) {
                    item {
                        InfoCard(
                            tone = Tone.WARNING,
                            text = "Vorsicht bei Apps, die man selten, aber im Ernstfall braucht – zum Beispiel Bank, Arzt oder Notruf.",
                        )
                    }
                }
                items(s.value, key = { it.packageName }) { app ->
                    AppRow(app) { onUninstall(app) }
                }
            }
        }
}

@Composable
private fun AppRow(app: AppInfo, onUninstall: () -> Unit) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(72.dp)) {
                    app.icon?.let { Image(it.asImageBitmap(), null, Modifier.size(72.dp)) }
                }
                Column(Modifier.padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(app.label, style = MaterialTheme.typography.titleLarge)
                    val last = if (app.lastUsedMillis > 0) {
                        "Zuletzt benutzt: " + GermanFormat.daysAgo((System.currentTimeMillis() - app.lastUsedMillis) / 86_400_000L)
                    } else {
                        "Lange nicht benutzt (Android hat keinen Eintrag)"
                    }
                    Text(last, style = MaterialTheme.typography.bodyMedium)
                    if (app.sizeBytes > 0) Text("Belegt ${GermanFormat.bytes(app.sizeBytes)}", style = MaterialTheme.typography.bodyMedium)
                }
            }
            DangerButton("Deinstallieren", onClick = onUninstall)
        }
    }
}
