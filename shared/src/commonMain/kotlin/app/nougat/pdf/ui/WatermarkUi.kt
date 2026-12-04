package app.nougat.pdf.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.nougat.pdf.engine.PageRanges
import app.nougat.pdf.engine.PdfProtection
import app.nougat.pdf.engine.Watermark
import app.nougat.pdf.engine.WatermarkKind
import app.nougat.pdf.engine.WatermarkLayout
import app.nougat.pdf.engine.WatermarkPosition
import app.nougat.pdf.i18n.Str
import app.nougat.pdf.i18n.tr
import app.nougat.pdf.viewer.ViewerState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private fun positionName(p: WatermarkPosition) = tr(
    when (p) {
        WatermarkPosition.Diagonal -> Str.WmDiagonal
        WatermarkPosition.Center -> Str.WmCenter
        WatermarkPosition.Top -> Str.WmTop
        WatermarkPosition.Bottom -> Str.WmBottom
        WatermarkPosition.TopLeft -> Str.WmTopLeft
        WatermarkPosition.TopRight -> Str.WmTopRight
        WatermarkPosition.BottomLeft -> Str.WmBottomLeft
        WatermarkPosition.BottomRight -> Str.WmBottomRight
        WatermarkPosition.Tiled -> Str.WmTiled
    },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Chips(values: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (v in values) {
            FilterChip(
                selected = v == selected,
                onClick = { onPick(v) },
                label = { Text(label(v)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

/** Filigrane : texte, image ou page d'un PDF ; position, transparence, taille, pages. */
@Composable
fun WatermarkDialog(state: ViewerState, onDismiss: () -> Unit) {
    val count = state.session?.pageCount ?: 1
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf(WatermarkKind.Text) }
    var text by remember { mutableStateOf(tr(Str.WmDefaultText)) }
    var path by remember { mutableStateOf<String?>(null) }
    var pdfPage by remember { mutableStateOf("1") }
    var position by remember { mutableStateOf(WatermarkPosition.Diagonal) }
    var opacity by remember { mutableStateOf(0.25f) }
    var scale by remember { mutableStateOf(0.6f) }
    var color by remember { mutableStateOf(0xFFC62828.toInt()) }
    var pages by remember { mutableStateOf("") }
    val chosen = PageRanges.parse(pages, count)
    val ready = chosen != null && when (kind) {
        WatermarkKind.Text -> text.isNotBlank()
        else -> path != null
    }
    val mark = Watermark(kind, text.trim(), path, (pdfPage.toIntOrNull() ?: 1) - 1, position, opacity, scale, color)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(NougatIcons.Watermark, contentDescription = null) },
        title = { Text(tr(Str.Watermark)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chips(WatermarkKind.entries, kind, { tr(when (it) { WatermarkKind.Text -> Str.WmText; WatermarkKind.Image -> Str.WmImage; WatermarkKind.PdfPage -> Str.WmPdf }) }) {
                    kind = it
                    path = null
                }
                if (kind == WatermarkKind.Text) {
                    OutlinedTextField(value = text, onValueChange = { text = it.take(60) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    ColorRow(color) { color = it }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { scope.launch { state.pickWatermarkFile(kind)?.let { path = it } } }) { Text(tr(Str.WmChoose)) }
                        Text(path?.substringAfterLast('/')?.substringAfterLast('\\') ?: tr(Str.WmNoFile), style = MaterialTheme.typography.bodySmall)
                    }
                    if (kind == WatermarkKind.PdfPage) {
                        OutlinedTextField(
                            value = pdfPage, onValueChange = { v -> pdfPage = v.filter(Char::isDigit).take(4) },
                            label = { Text(tr(Str.WmPdfPage)) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    }
                }
                Text(tr(Str.WmPosition), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Chips(WatermarkPosition.entries, position, ::positionName) { position = it }
                Text(tr(Str.WmOpacity, (opacity * 100).roundToInt()), style = MaterialTheme.typography.labelLarge)
                Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.05f..1f)
                Text(tr(Str.WmSize, (scale * 100).roundToInt()), style = MaterialTheme.typography.labelLarge)
                Slider(value = scale, onValueChange = { scale = it }, valueRange = 0.1f..1f)
                OutlinedTextField(
                    value = pages, onValueChange = { pages = it.take(60) }, singleLine = true,
                    label = { Text(tr(Str.WmPages)) },
                    isError = chosen == null,
                    supportingText = if (chosen == null) ({ Text(tr(Str.WmPagesInvalid, count)) }) else null,
                    modifier = Modifier.fillMaxWidth(),
                )
                WatermarkPreview(mark, Modifier.align(Alignment.CenterHorizontally))
            }
        },
        confirmButton = { Button(enabled = ready, onClick = { state.addWatermark(mark, chosen.orEmpty()) }) { Text(tr(Str.WmApply)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr(Str.Cancel)) } },
    )
}

@Composable
private fun ColorRow(selected: Int, onPick: (Int) -> Unit) {
    val colors = listOf(0xFFC62828.toInt(), 0xFF757575.toInt(), 0xFF1565C0.toInt(), 0xFF2E7D32.toInt(), 0xFF000000.toInt())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (c in colors) {
            FilterChip(
                selected = c == selected, onClick = { onPick(c) },
                label = { Canvas(Modifier.size(18.dp)) { drawCircle(Color(c)) } },
            )
        }
    }
}

/** Apercu sur une page A4 : ou tombera le filigrane. */
@Composable
private fun WatermarkPreview(mark: Watermark, modifier: Modifier) {
    val ink = Color(mark.argb).copy(alpha = mark.opacity.coerceIn(0.15f, 1f))
    val outline = MaterialTheme.colorScheme.outline
    Canvas(modifier.width(105.dp).height(148.dp)) {
        drawRect(Color.White)
        drawRect(outline, style = Stroke(1f))
        val ratio = if (mark.kind == WatermarkKind.Text) 0.72f / (mark.text.length.coerceAtLeast(1) * 0.6f) else 0.75f
        val frames = WatermarkLayout.frames(mark.position, mark.scale, size.width, size.height, 1f, ratio)
        for (f in frames) {
            // Repere de la page : origine en bas ; Compose : en haut.
            val cy = size.height - f.cy
            rotate(-f.angle, Offset(f.cx, cy)) {
                drawRect(ink, topLeft = Offset(f.cx - f.width / 2, cy - f.height / 2), size = Size(f.width, f.height))
            }
        }
    }
}

/** Proteger : mot de passe pour ouvrir (facultatif) et droits (imprimer, copier, modifier). */
@Composable
fun ProtectDialog(state: ViewerState, onDismiss: () -> Unit) {
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var print by remember { mutableStateOf(true) }
    var copy by remember { mutableStateOf(true) }
    var edit by remember { mutableStateOf(true) }
    val mismatch = second.isNotEmpty() && first != second
    val protection = PdfProtection(first.ifEmpty { null }, print, copy, edit)
    val ready = !mismatch && first == second && (first.isNotEmpty() || protection.restricted)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Lock, contentDescription = null) },
        title = { Text(tr(Str.ProtectWithPassword)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr(Str.PasswordWarning), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = first, onValueChange = { first = it }, label = { Text(tr(Str.ProtectOpenPassword)) }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = second, onValueChange = { second = it }, label = { Text(tr(Str.Password)) }, singleLine = true,
                    isError = mismatch,
                    supportingText = if (mismatch) ({ Text(tr(Str.PasswordsDiffer)) }) else null,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(tr(Str.ProtectRights), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                CheckRow(tr(Str.ProtectAllowPrint), print) { print = it }
                CheckRow(tr(Str.ProtectAllowCopy), copy) { copy = it }
                CheckRow(tr(Str.ProtectAllowEdit), edit) { edit = it }
                Text(tr(if (ready || mismatch) Str.ProtectRightsHint else Str.ProtectNothing), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { Button(enabled = ready, onClick = { state.setProtection(protection) }) { Text(tr(Str.Protect)) } },
        dismissButton = {
            Row {
                if (state.session?.password != null) TextButton(onClick = { state.setProtection(null) }) { Text(tr(Str.RemovePassword)) }
                TextButton(onClick = onDismiss) { Text(tr(Str.Cancel)) }
            }
        },
    )
}
