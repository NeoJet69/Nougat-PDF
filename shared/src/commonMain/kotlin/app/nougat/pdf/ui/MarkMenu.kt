package app.nougat.pdf.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import app.nougat.pdf.engine.InkMark
import app.nougat.pdf.engine.Mark
import app.nougat.pdf.engine.MarkEditing
import app.nougat.pdf.engine.NPoint
import app.nougat.pdf.engine.NormRect
import app.nougat.pdf.i18n.Str
import app.nougat.pdf.i18n.tr
import app.nougat.pdf.viewer.DocumentSession
import app.nougat.pdf.viewer.EditTools
import kotlin.math.abs
import kotlin.math.roundToInt

/** Ou s'ouvre le menu d'une annotation : point touche (pixels de la page), annotation visee ou null. */
class MarkMenuRequest(val at: Offset, val page: Int, val point: NPoint, val mark: Mark?)

private const val HANDLE_PX = 22f

private fun hitMark(marks: List<Mark>, page: Int, p: NPoint): Mark? = marks.lastOrNull { m ->
    m.page == page && when (m) {
        is InkMark -> m.points.any { abs(it.x - p.x) < 0.02f && abs(it.y - p.y) < 0.015f }
        else -> m.bounds().let { r -> p.x >= r.left - 0.01f && p.x <= r.right + 0.01f && p.y >= r.top - 0.01f && p.y <= r.bottom + 0.01f }
    }
}

/** Remplace [old] par [new] dans les annotations (et dans la selection). */
private fun replaceMark(session: DocumentSession, tools: EditTools, old: Mark, new: Mark) {
    val i = session.marks.indexOf(old)
    if (i >= 0) session.marks[i] = new
    tools.selectedMark = new
}

/**
 * Gestes sur les annotations, avant ceux de l'outil : clic droit ou appui long = menu (et choix de
 * l'annotation) ; glisser une annotation choisie = la deplacer ; son coin bas droit = la redimensionner.
 */
fun Modifier.markGestures(session: DocumentSession, tools: EditTools, page: Int, onMenu: (MarkMenuRequest) -> Unit): Modifier =
    pointerInput(page) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val w = size.width.toFloat()
            val h = size.height.toFloat()
            fun norm(o: Offset) = NPoint((o.x / w).coerceIn(0f, 1f), (o.y / h).coerceIn(0f, 1f))
            val p = norm(down.position)
            if (currentEvent.buttons.isSecondaryPressed) {
                down.consume()
                val hit = hitMark(session.marks, page, p)
                tools.selectedMark = hit
                onMenu(MarkMenuRequest(down.position, page, p, hit))
                return@awaitEachGesture
            }
            val sel = tools.selectedMark?.takeIf { it.page == page && it in session.marks }
            if (sel != null) {
                val r = sel.bounds()
                val corner = Offset(r.right * w, r.bottom * h)
                val onHandle = (down.position - corner).getDistance() <= HANDLE_PX * 1.4f
                val inside = p.x in r.left..r.right && p.y in r.top..r.bottom
                if (onHandle || inside) {
                    down.consume()
                    var current: Mark = sel
                    var last = down.position
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) { c.consume(); break }
                        val d = c.position - last
                        last = c.position
                        c.consume()
                        val next = if (onHandle) {
                            val b = current.bounds()
                            MarkEditing.resized(current, NormRect(b.left, b.top, c.position.x / w, c.position.y / h))
                        } else {
                            MarkEditing.moved(current, d.x / w, d.y / h)
                        }
                        replaceMark(session, tools, current, next)
                        current = next
                    }
                    return@awaitEachGesture
                }
                tools.selectedMark = null
            }
            // Appui long sans bouger : le menu.
            val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val c = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                    if (!c.pressed) return@withTimeoutOrNull true
                    if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull true
                }
            }
            if (released == null) {
                val hit = hitMark(session.marks, page, p)
                if (hit == null && tools.clipboard == null) return@awaitEachGesture
                tools.selectedMark = hit
                onMenu(MarkMenuRequest(down.position, page, p, hit))
                // Le reste du geste ne doit pas dessiner.
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    ev.changes.forEach { it.consume() }
                    if (ev.changes.none { it.pressed }) break
                }
            }
        }
    }

/** Cadre pointille et poignee de l'annotation choisie. */
fun DrawScope.drawMarkSelection(mark: Mark) {
    val r = mark.bounds()
    val accent = Color(0xFF1E88E5)
    val tl = Offset(r.left * size.width - 4f, r.top * size.height - 4f)
    val sz = Size((r.right - r.left) * size.width + 8f, (r.bottom - r.top) * size.height + 8f)
    drawRect(accent, tl, sz, style = Stroke(1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 5f))))
    val corner = Offset(r.right * size.width + 4f, r.bottom * size.height + 4f)
    drawCircle(Color.White, HANDLE_PX / 2f + 2f, corner)
    drawCircle(accent, HANDLE_PX / 2f, corner)
}

/** Le menu : Copier, Couper, Coller, Dupliquer, Effacer. */
@Composable
fun MarkContextMenu(session: DocumentSession, tools: EditTools, request: MarkMenuRequest, onClose: () -> Unit) {
    val mark = request.mark
    Box(Modifier.offset { IntOffset(request.at.x.roundToInt(), request.at.y.roundToInt()) }) {
        DropdownMenu(expanded = true, onDismissRequest = onClose) {
            if (mark != null) {
                DropdownMenuItem(text = { Text(tr(Str.MarkCopy)) }, onClick = { tools.clipboard = mark; onClose() })
                DropdownMenuItem(text = { Text(tr(Str.MarkCut)) }, onClick = {
                    tools.clipboard = mark
                    session.marks.remove(mark)
                    tools.selectedMark = null
                    onClose()
                })
                DropdownMenuItem(text = { Text(tr(Str.MarkDuplicate)) }, onClick = {
                    val copy = MarkEditing.duplicated(mark)
                    session.marks.add(copy)
                    tools.selectedMark = copy
                    onClose()
                })
            }
            tools.clipboard?.let { clip ->
                DropdownMenuItem(text = { Text(tr(Str.MarkPaste)) }, onClick = {
                    val pasted = MarkEditing.placed(clip, request.page, request.point)
                    session.marks.add(pasted)
                    tools.selectedMark = pasted
                    onClose()
                })
            }
            if (mark != null) {
                DropdownMenuItem(text = { Text(tr(Str.MarkDelete)) }, onClick = {
                    session.marks.remove(mark)
                    tools.selectedMark = null
                    onClose()
                })
            }
        }
    }
}
