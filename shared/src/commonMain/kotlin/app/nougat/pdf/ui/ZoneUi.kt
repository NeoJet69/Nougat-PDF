package app.nougat.pdf.ui

import androidx.compose.foundation.Canvas
import app.nougat.pdf.engine.ZoneText
import app.nougat.pdf.engine.TextBlock
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import kotlin.math.roundToInt
import app.nougat.pdf.viewer.DocumentSession
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Alignment
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.Slider
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import app.nougat.pdf.engine.NormRect
import app.nougat.pdf.i18n.Str
import app.nougat.pdf.i18n.tr
import app.nougat.pdf.viewer.ViewerState
import app.nougat.pdf.viewer.ZoneOcrResult
import kotlin.math.max
import kotlin.math.min

/**
 * Tirer un cadre sur la page (souris ou doigt) ; au lacher, [onPicked] recoit la zone en fractions
 * de la page. Sert a l'OCR d'une zone (et a tout outil qui demande un rectangle).
 */
@Composable
fun AreaPickOverlay(page: Int, onPicked: (NormRect) -> Unit) {
    var start by remember(page) { mutableStateOf<Offset?>(null) }
    var end by remember(page) { mutableStateOf<Offset?>(null) }
    val accent = Color(0xFF1E88E5)
    Canvas(
        Modifier.fillMaxSize().pointerInput(page) {
            detectDragGestures(
                onDragStart = { o -> start = o; end = o },
                onDrag = { change, _ -> end = change.position },
                onDragEnd = {
                    val a = start
                    val b = end
                    start = null
                    end = null
                    if (a != null && b != null) {
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        val rect = NormRect(
                            (min(a.x, b.x) / w).coerceIn(0f, 1f), (min(a.y, b.y) / h).coerceIn(0f, 1f),
                            (max(a.x, b.x) / w).coerceIn(0f, 1f), (max(a.y, b.y) / h).coerceIn(0f, 1f),
                        )
                        if (rect.right - rect.left > 0.01f && rect.bottom - rect.top > 0.005f) onPicked(rect)
                    }
                },
                onDragCancel = { start = null; end = null },
            )
        },
    ) {
        drawRect(Color(0x14000000))
        val a = start ?: return@Canvas
        val b = end ?: return@Canvas
        val tl = Offset(min(a.x, b.x), min(a.y, b.y))
        val sz = Size(kotlin.math.abs(a.x - b.x), kotlin.math.abs(a.y - b.y))
        drawRect(accent.copy(alpha = 0.15f), tl, sz)
        drawRect(accent, tl, sz, style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))))
    }
}

/** Le texte lu dans la zone : a corriger, copier, ou poser en note sur la page. */
@Composable
fun ZoneOcrDialog(state: ViewerState, result: ZoneOcrResult) {
    var text by remember(result) { mutableStateOf(result.text) }
    AlertDialog(
        onDismissRequest = { state.zoneOcrResult = null },
        icon = { Icon(NougatIcons.Scan, contentDescription = null) },
        title = { Text(tr(Str.ZoneOcr)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 360.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { state.addZoneText(result, text) }, enabled = text.isNotBlank()) { Text(tr(Str.ZoneOcrAdd)) }
                    TextButton(onClick = { state.zoneOcrResult = null; state.startZoneOcr() }) { Text(tr(Str.ZoneOcrAgain)) }
                }
            }
        },
        confirmButton = { Button(onClick = { state.copyZoneText(text) }, enabled = text.isNotBlank()) { Text(tr(Str.ZoneOcrCopy)) } },
        dismissButton = { TextButton(onClick = { state.zoneOcrResult = null }) { Text(tr(Str.Close)) } },
    )
}

/** Apres le cadre du rognage a la main : cette page seulement, ou toutes les pages. */
@Composable
fun CropChoiceDialog(state: ViewerState) {
    AlertDialog(
        onDismissRequest = { state.cropChoice = null },
        icon = { Icon(NougatIcons.Crop, contentDescription = null) },
        title = { Text(tr(Str.CropManual)) },
        text = { Text(tr(Str.CropWhichPages)) },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { state.cropToZone(allPages = false) }) { Text(tr(Str.CropThisPage)) }
                Button(onClick = { state.cropToZone(allPages = true) }) { Text(tr(Str.CropAllPages)) }
            }
        },
        dismissButton = { TextButton(onClick = { state.cropChoice = null }) { Text(tr(Str.Cancel)) } },
    )
}

/** Redresser a la main : un curseur d'angle, l'apercu de la page tourne, avec une grille. */
@Composable
fun StraightenDialog(state: ViewerState, session: DocumentSession, page: Int) {
    var degrees by remember(page) { mutableStateOf(0f) }
    var image by remember(page) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(page) { image = runCatching { session.thumbnail(page, 360) }.getOrNull() }
    AlertDialog(
        onDismissRequest = { state.manualStraightenPage = null },
        icon = { Icon(NougatIcons.Straighten, contentDescription = null) },
        title = { Text(tr(Str.StraightenManual)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(240.dp).clipToBounds(), contentAlignment = Alignment.Center) {
                    image?.let {
                        // Angle positif = sens inverse des aiguilles d'une montre, comme sur la page.
                        Image(it, contentDescription = null, modifier = Modifier.fillMaxSize().rotate(-degrees))
                    }
                    Canvas(Modifier.fillMaxSize()) {
                        val step = size.minDimension / 8f
                        var x = step
                        while (x < size.width) {
                            drawLine(Color(0x553B82F6), Offset(x, 0f), Offset(x, size.height))
                            x += step
                        }
                        var y = step
                        while (y < size.height) {
                            drawLine(Color(0x553B82F6), Offset(0f, y), Offset(size.width, y))
                            y += step
                        }
                    }
                }
                Text(tr(Str.StraightenAngle, ((degrees * 10).roundToInt() / 10f).toString()))
                Slider(value = degrees, onValueChange = { degrees = (it * 2).roundToInt() / 2f }, valueRange = -15f..15f, steps = 59)
                Text(tr(Str.StraightenHint), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { state.rotatePageContent(page, degrees, allPages = true) }, enabled = degrees != 0f) { Text(tr(Str.CropAllPages)) }
                Button(onClick = { state.rotatePageContent(page, degrees, allPages = false) }, enabled = degrees != 0f) { Text(tr(Str.CropThisPage)) }
            }
        },
        dismissButton = { TextButton(onClick = { state.manualStraightenPage = null }) { Text(tr(Str.Cancel)) } },
    )
}

/**
 * Mode Lire : selectionner du texte pour le copier. Souris : glisser. Doigt : appui long, puis
 * glisser. Les lignes choisies sont surlignees et copiees au lacher ; un toucher efface.
 */
@Composable
fun TextSelectOverlay(state: ViewerState, session: DocumentSession, page: Int) {
    var selected by remember(page, session) { mutableStateOf<List<TextBlock>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val highlight = Color(0x553B82F6)
    Canvas(
        Modifier.fillMaxSize().pointerInput(page, session) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (selected.isNotEmpty()) selected = emptyList()
                val mouse = down.type == PointerType.Mouse
                if (mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                // Souris : il faut bouger un peu ; doigt : appui long (sinon la page defile normalement).
                val started: PointerInputChange? = if (mouse) {
                    var moved: PointerInputChange? = null
                    while (moved == null) {
                        val e = awaitPointerEvent()
                        val c = e.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                        if (!c.pressed) return@awaitEachGesture
                        if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = c
                    }
                    moved
                } else {
                    awaitLongPressOrCancellation(down.id)
                }
                if (started == null) return@awaitEachGesture
                started.consume()
                val w = size.width.toFloat()
                val h = size.height.toFloat()
                val from = down.position
                var blocks: List<TextBlock>? = null
                scope.launch { blocks = runCatching { session.textBlocks(page) }.getOrDefault(emptyList()) }
                fun update(to: Offset) {
                    val b = blocks ?: return
                    selected = ZoneText.selectBetween(b, from.x / w, from.y / h, to.x / w, to.y / h)
                }
                update(started.position)
                var last = started.position
                while (true) {
                    val e = awaitPointerEvent()
                    val c = e.changes.firstOrNull { it.id == down.id } ?: break
                    if (!c.pressed) break
                    c.consume()
                    last = c.position
                    update(last)
                }
                update(last)
                val text = ZoneText.joined(selected)
                if (text.isNotBlank()) {
                    state.files.copyText(text)
                    state.showToast(tr(Str.ZoneOcrCopied))
                }
            }
        },
    ) {
        for (b in selected) {
            drawRect(
                highlight,
                topLeft = Offset(b.rect.left * size.width, b.rect.top * size.height),
                size = Size((b.rect.right - b.rect.left) * size.width, (b.rect.bottom - b.rect.top) * size.height),
            )
        }
    }
}
