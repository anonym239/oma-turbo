package de.omaturbo.app.ui.steps

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.omaturbo.app.CleanupViewModel
import de.omaturbo.app.DupState
import de.omaturbo.app.data.MediaItem
import de.omaturbo.app.ui.MediaPermissionGate
import de.omaturbo.app.ui.StepNav
import de.omaturbo.app.ui.components.BigButton
import de.omaturbo.app.ui.components.BigOutlinedButton
import de.omaturbo.app.ui.components.ConfirmDialog
import de.omaturbo.app.ui.components.InfoCard
import de.omaturbo.app.ui.components.LoadingBox
import de.omaturbo.app.ui.components.MediaThumb
import de.omaturbo.app.ui.components.StepScaffold
import de.omaturbo.app.ui.components.Tone
import de.omaturbo.app.ui.rememberTrashLauncher
import de.omaturbo.core.DuplicateGroup
import de.omaturbo.core.GermanFormat
import de.omaturbo.core.GroupKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val KeepGreen = Color(0xFF2E7D32)

@Composable
fun DuplicatesStep(vm: CleanupViewModel, nav: StepNav) {
    var confirm by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<Pair<DuplicateGroup, Long>?>(null) }
    val trash = rememberTrashLauncher(vm) { ok -> if (ok) message = "Erledigt: Die Fotos liegen jetzt im Papierkorb." }
    val selected = vm.selectedDuplicates()

    StepScaffold(
        stepNumber = nav.number, stepCount = nav.count, title = nav.title,
        onBack = nav.onBack, onSkip = nav.onNext,
        onNext = { if (selected.isNotEmpty()) confirm = true else nav.onNext() },
    ) {
        MediaPermissionGate {
            LaunchedEffect(Unit) { if (vm.dupState is DupState.Idle) vm.scanDuplicates() }
            when (val s = vm.dupState) {
                DupState.Idle -> LoadingBox("Einen Moment …")
                is DupState.Scanning -> LoadingBox(
                    text = s.phase,
                    progress = if (s.total > 0) s.done.toFloat() / s.total else null,
                    detail = (if (s.total > 0) "${s.done} von ${s.total}\n" else "") +
                        "Das kann ein paar Minuten dauern. Du kannst das Handy dabei liegen lassen.",
                )
                is DupState.Failed -> InfoCard(tone = Tone.WARNING, text = "Die Suche hat nicht geklappt: ${s.message}") {
                    BigButton("Noch einmal versuchen", onClick = vm::scanDuplicates)
                }
                is DupState.Done -> if (s.groups.isEmpty()) {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        message?.let { InfoCard(tone = Tone.SUCCESS, text = it) }
                        InfoCard(
                            tone = Tone.SUCCESS,
                            text = "Keine doppelten Fotos gefunden. Turbo hat ${s.scanned} Fotos geprüft.",
                        )
                    }
                } else {
                    DuplicateList(vm, s, message, onPreview = { g, id -> preview = g to id })
                }
            }
        }
    }

    if (confirm) {
        ConfirmDialog(
            title = "In den Papierkorb legen?",
            text = "${GermanFormat.count(selected.size, "Foto", "Fotos")} (${GermanFormat.bytes(selected.sumOf { it.sizeBytes })}) " +
                "kommen in den Papierkorb. Android fragt gleich noch einmal nach.\n\n" +
                "Du kannst sie 30 Tage lang in der Galerie wiederherstellen.",
            confirmText = "Ja, in den Papierkorb",
            dismissText = "Nein, nichts löschen",
            onConfirm = { confirm = false; message = null; trash(selected) },
            onDismiss = { confirm = false },
        )
    }

    val done = vm.dupState as? DupState.Done
    preview?.let { (group, id) ->
        val current = done?.groups?.firstOrNull { g -> g.items.any { it.id == id } } ?: group
        val item = done?.photos?.get(id)
        if (item == null) {
            preview = null
        } else {
            PhotoPreview(
                item = item,
                isKeeper = current.keeperId == id,
                isSelected = id in vm.dupSelection,
                onToggle = { vm.toggleDuplicate(current, id) },
                onKeep = { vm.keepInstead(current, id) },
                onClose = { preview = null },
            )
        }
    }
}

@Composable
private fun DuplicateList(
    vm: CleanupViewModel,
    s: DupState.Done,
    message: String?,
    onPreview: (DuplicateGroup, Long) -> Unit,
) {
    val selected = vm.selectedDuplicates()
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        if (message != null) item { InfoCard(tone = Tone.SUCCESS, text = message) }
        item {
            InfoCard(
                title = "${GermanFormat.count(s.groups.size, "Gruppe", "Gruppen")} gefunden",
                text = "Ausgewählt: ${GermanFormat.count(selected.size, "Foto", "Fotos")} " +
                    "(${GermanFormat.bytes(selected.sumOf { it.sizeBytes })}).\n\n" +
                    "Grüner Rahmen = dieses Foto bleibt immer.\n" +
                    "Exakt gleiche Kopien sind schon angehakt. Bei nur ähnlichen Fotos entscheidest du selbst.\n" +
                    "Tippe auf ein Foto, um es groß zu sehen.",
            )
        }
        items(s.groups, key = { g -> g.items.joinToString(",") { it.id.toString() } }) { group ->
            GroupCard(vm, group, s.photos, onPreview)
        }
    }
}

@Composable
private fun GroupCard(
    vm: CleanupViewModel,
    group: DuplicateGroup,
    photos: Map<Long, MediaItem>,
    onPreview: (DuplicateGroup, Long) -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (group.kind == GroupKind.EXACT) "Exakt gleich (${group.items.size} Fotos)" else "Sehr ähnlich (${group.items.size} Fotos)",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                items(group.items, key = { it.id }) { c ->
                    photos[c.id]?.let { item -> PhotoTile(
                        item = item,
                        isKeeper = c.id == group.keeperId,
                        isSelected = c.id in vm.dupSelection,
                        onClick = { onPreview(group, c.id) },
                        onToggle = { vm.toggleDuplicate(group, c.id) },
                    ) }
                }
            }
        }
    }
}

@Composable
private fun PhotoTile(item: MediaItem, isKeeper: Boolean, isSelected: Boolean, onClick: () -> Unit, onToggle: () -> Unit) {
    val border = when {
        isKeeper -> BorderStroke(6.dp, KeepGreen)
        isSelected -> BorderStroke(6.dp, MaterialTheme.colorScheme.error)
        else -> BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    Column(Modifier.width(170.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(170.dp).border(border, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(6.dp)) {
            MediaThumb(item.uri, Modifier.size(158.dp), contentDescription = item.name)
            if (isKeeper) {
                Badge("Bleibt", KeepGreen, Modifier.align(Alignment.BottomStart))
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                ) {
                    Checkbox(checked = isSelected, onCheckedChange = { onToggle() }, modifier = Modifier.size(52.dp))
                }
                if (isSelected) Badge("Löschen", MaterialTheme.colorScheme.error, Modifier.align(Alignment.BottomStart))
            }
        }
        Text(GermanFormat.bytes(item.sizeBytes), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Badge(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier.padding(4.dp).background(color, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun PhotoPreview(
    item: MediaItem,
    isKeeper: Boolean,
    isSelected: Boolean,
    onToggle: () -> Unit,
    onKeep: () -> Unit,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().padding(12.dp),
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val ratio = if (item.width > 0 && item.height > 0) item.width.toFloat() / item.height else 1f
                MediaThumb(
                    item.uri,
                    Modifier.fillMaxWidth().aspectRatio(ratio.coerceIn(0.5f, 2f)).heightIn(max = 520.dp),
                    sizePx = 1080,
                    contentDescription = item.name,
                )
                val date = item.dateTakenMillis.takeIf { it > 0 } ?: item.dateModifiedMillis
                Text(
                    buildString {
                        append(GermanFormat.bytes(item.sizeBytes))
                        if (item.width > 0) append(" · ${item.width} × ${item.height} Pixel")
                        if (date > 0) append("\nAufgenommen: ${SimpleDateFormat("d. MMMM yyyy", Locale.GERMANY).format(Date(date))}")
                        if (item.relativePath.isNotBlank()) append("\nOrdner: ${item.relativePath.trimEnd('/')}")
                        if (item.isFavorite) append("\nAls Favorit markiert")
                    },
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (isKeeper) {
                    InfoCard(tone = Tone.SUCCESS, text = "Dieses Foto bleibt erhalten.")
                } else {
                    BigButton(if (isSelected) "Nicht löschen" else "Zum Löschen auswählen", onClick = onToggle)
                    BigOutlinedButton("Lieber dieses Foto behalten", onClick = { onKeep(); onClose() })
                }
                BigOutlinedButton("Schließen", onClick = onClose)
            }
        }
    }
}
