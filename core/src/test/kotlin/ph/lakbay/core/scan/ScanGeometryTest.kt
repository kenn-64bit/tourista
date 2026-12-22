package ph.lakbay.core.scan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.lakbay.core.ClaimStatus

class ScanGeometryTest {
    @Test
    fun `the square is centred and takes a share of the shorter side`() {
        val square = ScanSquare.centred(1000f, 2000f)
        assertEquals(620f, square.size, 0.01f)
        assertEquals(190f, square.left, 0.01f)
        assertEquals(690f, square.top, 0.01f)
    }

    @Test
    fun `only a point inside the square counts`() {
        val square = ScanSquare.centred(1000f, 2000f)
        assertTrue(square.contains(ViewPoint(500f, 1000f)))
        assertFalse(square.contains(ViewPoint(100f, 1000f)))
        assertFalse(square.contains(ViewPoint(500f, 200f)))
    }

    @Test
    fun `a centre-crop frame maps its middle to the middle of the view`() {
        val p = ScanGeometry.frameToView(480f, 640f, 960f, 1280f, 1080f, 2400f)
        assertEquals(540f, p.x, 0.01f)
        assertEquals(1200f, p.y, 0.01f)
    }

    @Test
    fun `a taller view crops the sides of the frame`() {
        // Frame 1000x1000 in a 500x1000 view: scale 1, the left 250 px are cropped.
        val p = ScanGeometry.frameToView(250f, 0f, 1000f, 1000f, 500f, 1000f)
        assertEquals(0f, p.x, 0.01f)
        assertEquals(0f, p.y, 0.01f)
    }

    @Test
    fun `a turned frame swaps its sides`() {
        assertEquals(480 to 640, ScanGeometry.shownSize(640, 480, 90))
        assertEquals(640 to 480, ScanGeometry.shownSize(640, 480, 180))
    }

    @Test
    fun `every refusal has a reason and an award has none`() {
        for (status in ClaimStatus.entries) {
            if (status == ClaimStatus.AWARDED) {
                assertEquals("", ScanMessages.reason(status))
            } else {
                assertNotEquals("", ScanMessages.reason(status))
            }
        }
    }

    @Test
    fun `a point keeps its place on the picture whichever way the buffer is turned`() {
        // A 640x480 buffer, point 100 across and 40 down from the top left.
        val turned90 = ScanGeometry.upright(100f, 40f, 640f, 480f, 90)
        assertEquals(440f, turned90.x, 0.01f)
        assertEquals(100f, turned90.y, 0.01f)
        val turned180 = ScanGeometry.upright(100f, 40f, 640f, 480f, 180)
        assertEquals(540f, turned180.x, 0.01f)
        assertEquals(440f, turned180.y, 0.01f)
        val turned270 = ScanGeometry.upright(100f, 40f, 640f, 480f, 270)
        assertEquals(40f, turned270.x, 0.01f)
        assertEquals(540f, turned270.y, 0.01f)
        val same = ScanGeometry.upright(100f, 40f, 640f, 480f, 0)
        assertEquals(100f, same.x, 0.01f)
    }
}
