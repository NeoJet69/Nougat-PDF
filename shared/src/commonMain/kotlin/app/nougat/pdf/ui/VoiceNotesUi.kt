package app.nougat.pdf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.nougat.pdf.engine.VoiceNotes
import app.nougat.pdf.i18n.Str
import app.nougat.pdf.i18n.tr
import app.nougat.pdf.viewer.ViewerState

private val SpeakerColors = listOf(Color(0xFF1E88E5), Color(0xFFD81B60), Color(0xFF43A047), Color(0xFFFB8C00), Color(0xFF8E24AA))

/**
 * Notes vocales : gros bouton Enregistrer / Arreter, la personne qui parle (un toucher pour
 * changer), les phrases au fur et a mesure, puis « Creer le PDF ».
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceNotesDialog(state: ViewerState) {
    val v = state.voice
    var renaming by remember { mutableIntStateOf(-1) }
    var newName by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    LaunchedEffect(v.segments.size, v.partial) {
        val count = v.segments.size + if (v.partial.isNotBlank()) 1 else 0
        if (count > 0) list.animateScrollToItem(count - 1)
    }
    AlertDialog(
        onDismissRequest = {},
        icon = { Icon(NougatIcons.Mic, contentDescription = null) },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr(Str.VoiceNotes), modifier = Modifier.weight(1f))
                IconButton(onClick = state::closeVoiceNotes) { Icon(Icons.Filled.Close, tr(Str.Close)) }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = v.title, onValueChange = { v.title = it.take(80) }, label = { Text(tr(Str.VoiceTitle)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    val color = if (v.recording) Color(0xFFE53935) else MaterialTheme.colorScheme.primary
                    Box(
                        Modifier.size(64.dp).clip(CircleShape).background(color)
                            .clickable { if (v.recording) state.stopRecording() else state.startRecording() },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (v.recording) Box(Modifier.size(22.dp).background(Color.White)) else Icon(NougatIcons.Mic, null, tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    Column {
                        Text(VoiceNotes.clock(v.elapsed), style = MaterialTheme.typography.headlineSmall)
                        Text(tr(if (v.recording) Str.VoiceListening else Str.VoiceTapToRecord), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(tr(Str.VoiceWhoSpeaks), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    v.speakers.forEachIndexed { i, name ->
                        FilterChip(
                            selected = v.speaker == i,
                            onClick = { if (v.speaker == i) { renaming = i; newName = name } else v.speaker = i },
                            label = { Text(name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SpeakerColors[i % SpeakerColors.size],
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                    if (v.speakers.size < 8) {
                        TextButton(onClick = { v.speakers.add(tr(Str.VoiceSpeaker, v.speakers.size + 1)); v.speaker = v.speakers.size - 1 }) { Text("+") }
                    }
                }
                Text(tr(Str.VoiceRenameHint), style = MaterialTheme.typography.bodySmall, color = LocalNougatPalette.current.muted)
                LazyColumn(state = list, modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp, max = 260.dp)) {
                    itemsIndexed(v.segments) { i, seg ->
                        Row(Modifier.padding(vertical = 3.dp).clickable {
                            // Toucher une phrase : la donner a la personne suivante (correction).
                            v.segments[i] = seg.copy(speaker = (seg.speaker + 1) % v.speakers.size.coerceAtLeast(1))
                        }) {
                            Text(
                                v.speakers.getOrElse(seg.speaker) { "?" } + " ",
                                color = SpeakerColors[seg.speaker % SpeakerColors.size], fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(seg.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (v.partial.isNotBlank()) {
                        item { Text(v.partial + " …", style = MaterialTheme.typography.bodyMedium, color = LocalNougatPalette.current.muted) }
                    }
                }
                CheckRow(tr(Str.VoiceAddSummary), v.summarize) { v.summarize = it }
                DeviceAiNote(state)
                v.warning?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (v.languageMissing) OutlinedButton(onClick = state::installVoiceLanguage) { Text(tr(Str.VoiceDownloadLanguage)) }
                Text(tr(Str.VoicePrivacy), style = MaterialTheme.typography.bodySmall, color = LocalNougatPalette.current.muted)
                Box(Modifier.height(2.dp))
            }
        },
        confirmButton = { Button(onClick = state::createVoicePdf, enabled = v.segments.isNotEmpty() || v.partial.isNotBlank()) { Text(tr(Str.VoiceCreatePdf)) } },
    )
    if (renaming >= 0) {
        AlertDialog(
            onDismissRequest = { renaming = -1 },
            title = { Text(tr(Str.VoiceRename)) },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it.take(30) }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    if (newName.isNotBlank() && renaming < v.speakers.size) v.speakers[renaming] = newName.trim()
                    renaming = -1
                }) { Text(tr(Str.Ok)) }
            },
            dismissButton = { TextButton(onClick = { renaming = -1 }) { Text(tr(Str.Cancel)) } },
        )
    }
}
