package de.omaturbo.app.ui.steps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.omaturbo.app.data.SettingsLinks
import de.omaturbo.app.ui.StepNav
import de.omaturbo.app.ui.components.BigButton
import de.omaturbo.app.ui.components.InfoCard
import de.omaturbo.app.ui.components.StepScaffold
import de.omaturbo.app.ui.components.Tone

@Composable
fun ChromeStep(nav: StepNav) {
    val context = LocalContext.current
    val installed = remember { SettingsLinks.isChromeInstalled(context) }
    var failed by remember { mutableStateOf(false) }

    StepScaffold(
        stepNumber = nav.number, stepCount = nav.count, title = nav.title,
        onBack = nav.onBack, onSkip = nav.onNext, onNext = nav.onNext,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (!installed) {
                InfoCard(text = "Chrome ist auf diesem Handy nicht installiert. Diesen Schritt kannst du überspringen.")
            } else {
            Text(
                "Viele offene Tabs machen Chrome langsam und kosten Speicher. So schließt du alle auf einmal:",
                style = MaterialTheme.typography.bodyLarge,
            )
            GuideStep(1, "Oben rechts auf das Kästchen mit der Zahl tippen.") { TabButtonPicture() }
            GuideStep(2, "Oben rechts auf die drei Punkte tippen.") { TabOverviewPicture() }
            GuideStep(3, "„Alle Tabs schließen“ antippen.") { MenuPicture() }
            GuideStep(4, "Falls Chrome nachfragt: noch einmal „Alle Tabs schließen“ antippen.") {}
            InfoCard(
                text = "Je nach Chrome-Version sieht es etwas anders aus. Turbo darf Chrome-Tabs nicht selbst schließen – " +
                    "das erlaubt Android nicht. Danach mit der Zurück-Taste wieder zu Turbo kommen.",
            )
            if (failed) InfoCard(tone = Tone.WARNING, text = "Chrome ließ sich nicht öffnen.")
            BigButton("Chrome öffnen", onClick = { failed = !SettingsLinks.openChrome(context) })
            }
        }
    }
}

@Composable
private fun GuideStep(number: Int, text: String, picture: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$number", color = MaterialTheme.colorScheme.onPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(14.dp))
                Text(text, style = MaterialTheme.typography.titleLarge)
            }
            picture()
        }
    }
}

/** Highlight ring + "hier tippen" label around the element to tap. */
@Composable
private fun Highlight(content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.border(5.dp, MaterialTheme.colorScheme.tertiary, RoundedCornerShape(16.dp)).padding(6.dp),
            contentAlignment = Alignment.Center,
        ) { content() }
        Text("▲", color = MaterialTheme.colorScheme.tertiary, fontSize = 30.sp)
        Text("hier tippen", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun PhoneFrame(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) { Box(Modifier.padding(12.dp)) { content() } }
}

@Composable
private fun TabCounter() {
    Box(
        Modifier.size(46.dp).border(3.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(9.dp)),
        contentAlignment = Alignment.Center,
    ) { Text("12", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun TabButtonPicture() = PhoneFrame {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Filled.Home, null, Modifier.size(40.dp).padding(top = 6.dp))
        Box(
            Modifier.weight(1f).height(52.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(26.dp)),
            contentAlignment = Alignment.CenterStart,
        ) { Text("www.beispiel.de", Modifier.padding(start = 16.dp), style = MaterialTheme.typography.bodyMedium, maxLines = 1) }
        Highlight { TabCounter() }
        Icon(Icons.Filled.MoreVert, null, Modifier.size(40.dp).padding(top = 6.dp))
    }
}

@Composable
private fun TabOverviewPicture() = PhoneFrame {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Filled.Add, null, Modifier.size(44.dp).padding(top = 6.dp))
            Spacer(Modifier.weight(1f))
            Box(Modifier.padding(top = 6.dp, end = 12.dp)) { TabCounter() }
            Highlight { Icon(Icons.Filled.MoreVert, "drei Punkte", Modifier.size(46.dp)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(2) {
                Box(Modifier.weight(1f).aspectRatio(0.8f).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)))
            }
        }
    }
}

@Composable
private fun MenuPicture() = PhoneFrame {
    Column(Modifier.fillMaxWidth()) {
        listOf("Neuer Tab", "Neuer Inkognito-Tab", "Alle Tabs schließen", "Tabs auswählen", "Einstellungen").forEach { label ->
            val hl = label == "Alle Tabs schließen"
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .then(if (hl) Modifier.border(5.dp, MaterialTheme.colorScheme.tertiary, RoundedCornerShape(12.dp)) else Modifier)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }
    }
}
