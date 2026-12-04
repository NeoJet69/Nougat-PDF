package app.nougat.pdf.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MarkEditingTest {
    private val box = BoxMark(0, NormRect(0.1f, 0.1f, 0.3f, 0.2f), 0xFF000000.toInt())

    @Test
    fun moving_stays_inside_the_page() {
        val m = MarkEditing.moved(box, 0.9f, -0.5f) as BoxMark
        assertEquals(0.8f, m.rect.left, 0.0001f)
        assertEquals(0f, m.rect.top, 0.0001f)
        assertEquals(1f, m.rect.right, 0.0001f)
    }

    @Test
    fun resizing_text_scales_the_letters() {
        val t = TextMark(0, 0.2f, 0.2f, "Bonjour", 12f, 0, 595f, 842f)
        val b = t.bounds()
        val r = MarkEditing.resized(t, NormRect(b.left, b.top, b.right, b.top + (b.bottom - b.top) * 2f)) as TextMark
        assertEquals(24f, r.size, 0.01f)
    }

    @Test
    fun ink_points_follow_the_new_frame() {
        val ink = InkMark(0, listOf(NPoint(0.1f, 0.1f), NPoint(0.2f, 0.3f)), 0, 2f)
        val r = MarkEditing.resized(ink, NormRect(0.1f, 0.1f, 0.3f, 0.5f)) as InkMark
        assertEquals(0.3f, r.points[1].x, 0.0001f)
        assertEquals(0.5f, r.points[1].y, 0.0001f)
    }

    @Test
    fun paste_on_another_page_puts_the_corner_at_the_point() {
        val p = MarkEditing.placed(box, 3, NPoint(0.5f, 0.5f)) as BoxMark
        assertEquals(3, p.page)
        assertEquals(0.5f, p.rect.left, 0.0001f)
        assertEquals(0.5f, p.rect.top, 0.0001f)
        val d = MarkEditing.duplicated(box) as BoxMark
        assertTrue(d.rect.left > box.rect.left && d.rect.top > box.rect.top)
    }
}
