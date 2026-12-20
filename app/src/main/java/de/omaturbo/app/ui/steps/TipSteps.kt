package de.omaturbo.app.ui.steps

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import de.omaturbo.app.data.DeviceStats
import de.omaturbo.app.data.SettingsLinks
import de.omaturbo.app.ui.StepNav
import de.omaturbo.app.ui.components.BigButton
import de.omaturbo.app.ui.components.BigOutlinedButton
import de.omaturbo.app.ui.components.InfoCard
import de.omaturbo.app.ui.components.StepScaffold
import de.omaturbo.app.ui.components.Tone
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
private fun TipScaffold(nav: StepNav, content: @Composable ColumnScope.() -> Unit) {
    StepScaffold(
        stepNumber = nav.number, stepCount = nav.count, title = nav.title,
        onBack = nav.onBack, onSkip = nav.onNext, onNext = nav.onNext,
        nextLabel = if (nav.isLast) "Fertig" else "Weiter",
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@Composable
private fun Steps(vararg lines: String) {
    lines.forEachIndexed { i, line -> Text("${i + 1}. $line", style = MaterialTheme.typography.bodyLarge) }
}

@Composable
fun TipBatteryStep(nav: StepNav) {
    val context = LocalContext.current
    var notFound by remember { mutableStateOf<String?>(null) }
    TipScaffold(nav) {
        Text(
            "Manche Apps starten von selbst und laufen im Hintergrund weiter. Das kostet Akku und kann das Handy bremsen.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Steps(
            "Auf „Akku-Einstellungen öffnen“ tippen.",
            "Eine App antippen, die du selten brauchst.",
            "Die Hintergrund-Nutzung einschränken (heißt je nach Handy „Eingeschränkt“ oder „Optimiert“).",
        )
        InfoCard(
            tone = Tone.WARNING,
            text = "Nicht einschränken: WhatsApp, Telefon, Wecker, Kalender und Notruf-Apps – sonst kommen Nachrichten und Erinnerungen zu spät.",
        )
        BigButton("Akku-Einstellungen öffnen", onClick = {
            if (!SettingsLinks.battery(context)) notFound = "Diese Einstellung gibt es auf deinem Handy nicht."
        })
        val maker = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        BigOutlinedButton("Autostart-Verwaltung ($maker)", onClick = {
            if (!SettingsLinks.autostart(context)) {
                notFound = "Eine eigene Autostart-Seite hat dein Handy nicht – oder Turbo darf sie nicht öffnen. " +
                    "Die Akku-Einstellungen oben reichen."
            }
        })
        notFound?.let { InfoCard(tone = Tone.WARNING, text = it) }
    }
}

@Composable
fun TipAnimationsStep(nav: StepNav) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(SettingsLinks.animatorScale(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { scale = SettingsLinks.animatorScale(context) }
    TipScaffold(nav) {
        if (scale == 0f) {
            InfoCard(tone = Tone.SUCCESS, text = "Animationen sind schon ausgeschaltet. Hier gibt es nichts zu tun.")
        } else {
            Text(
                "Wenn sich Fenster öffnen, laufen kleine Animationen. Ohne sie wirkt das Handy flinker.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Steps(
                "Auf „Bedienungshilfen öffnen“ tippen.",
                "Je nach Handy „Farbe und Bewegung“, „Sichtbarkeit“ oder „Text und Anzeige“ öffnen.",
                "„Animationen entfernen“ einschalten.",
            )
            InfoCard(text = "Turbo darf das nicht selbst umstellen – das erlaubt Android nur in den Einstellungen.")
            BigButton("Bedienungshilfen öffnen", onClick = { SettingsLinks.accessibility(context) })
        }
    }
}

@Composable
fun TipUpdatesStep(nav: StepNav) {
    val context = LocalContext.current
    val patch = remember { parsePatch(Build.VERSION.SECURITY_PATCH) }
    TipScaffold(nav) {
        Text("Android-Version: ${Build.VERSION.RELEASE}", style = MaterialTheme.typography.titleLarge)
        if (patch != null) {
            Text(
                "Letztes Sicherheitsupdate: ${SimpleDateFormat("MMMM yyyy", Locale.GERMANY).format(patch.time)}",
                style = MaterialTheme.typography.titleLarge,
            )
            val months = monthsSince(patch)
            if (months >= 6) {
                InfoCard(
                    tone = Tone.WARNING,
                    text = "Das letzte Sicherheitsupdate ist $months Monate alt. Schau nach, ob es ein neues gibt. " +
                        "Ältere Handys bekommen manchmal keine Updates mehr – dann findet die Suche nichts.",
                )
            }
        }
        Text(
            "Updates machen das Handy sicherer und beheben oft Fehler, die es langsam machen.",
            style = MaterialTheme.typography.bodyLarge,
        )
        BigButton("Nach System-Updates suchen", onClick = { SettingsLinks.systemUpdate(context) })
        InfoCard(
            title = "Apps aktualisieren",
            text = "Im Play Store oben rechts auf das runde Profilbild tippen → „Apps und Gerät verwalten“ → „Alle aktualisieren“.",
        )
    }
}

@Composable
fun TipRestartStep(nav: StepNav) {
    val days = remember { DeviceStats.uptimeDays() }
    TipScaffold(nav) {
        Text(
            when (days) {
                0L -> "Dein Handy wurde heute neu gestartet. Sehr gut!"
                1L -> "Dein Handy läuft seit einem Tag ohne Neustart."
                else -> "Dein Handy läuft seit $days Tagen ohne Neustart."
            },
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            "Ein Neustart ab und zu (etwa einmal pro Woche) räumt den Arbeitsspeicher auf natürliche Weise auf.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Steps(
            "Die Ein/Aus-Taste an der Seite lange gedrückt halten. Bei manchen Handys zusammen mit der Lauter-Taste.",
            "„Neu starten“ antippen.",
        )
        InfoCard(text = "Turbo kann das Handy nicht selbst neu starten – das darf keine normale App.")
    }
}

private fun parsePatch(s: String?): Calendar? = runCatching {
    val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(s!!)!!
    Calendar.getInstance().apply { time = d }
}.getOrNull()

private fun monthsSince(c: Calendar): Int {
    val now = Calendar.getInstance()
    return (now.get(Calendar.YEAR) - c.get(Calendar.YEAR)) * 12 + (now.get(Calendar.MONTH) - c.get(Calendar.MONTH))
}
