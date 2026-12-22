package ph.lakbay.medals

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.lakbay.core.LandmarkCatalogue
import java.io.File

/** Checks the 20 medal files named in spec section 4: names, WebP format, 1024 px, transparency kept. */
class MedalAssetsTest {
    private val dir = File("src/main/assets/medals")

    private class WebpInfo(
        val width: Int,
        val height: Int,
        val hasAlpha: Boolean,
    )

    private fun le(
        b: ByteArray,
        from: Int,
        count: Int,
    ): Long = (0 until count).sumOf { (b[from + it].toLong() and 0xFF) shl (8 * it) }

    private fun readWebp(file: File): WebpInfo {
        val b = file.readBytes()
        assertEquals("RIFF", String(b, 0, 4, Charsets.US_ASCII))
        assertEquals("WEBP", String(b, 8, 4, Charsets.US_ASCII))
        return when (val kind = String(b, 12, 4, Charsets.US_ASCII)) {
            "VP8L" -> {
                val bits = le(b, 21, 4)
                WebpInfo(
                    (bits and 0x3FFF).toInt() + 1,
                    ((bits shr 14) and 0x3FFF).toInt() + 1,
                    ((bits shr 28) and 1L) == 1L,
                )
            }

            "VP8X" -> {
                WebpInfo(
                    le(b, 24, 3).toInt() + 1,
                    le(b, 27, 3).toInt() + 1,
                    (b[20].toInt() and 0x10) != 0,
                )
            }

            else -> {
                error("${file.name}: unexpected WebP chunk $kind (no transparency information)")
            }
        }
    }

    @Test
    fun exactlyTwentyFilesNamedByLandmarkId() {
        val want =
            LandmarkCatalogue.landmarks.flatMap { listOf("${it.id}.webp", "${it.id}-back.webp") }.sorted()
        val have =
            dir
                .listFiles()
                .orEmpty()
                .map { it.name }
                .sorted()
        assertEquals(want, have)
    }

    @Test
    fun everyFileIsA1024SquareWebpWithTransparency() {
        LandmarkCatalogue.landmarks.forEach { landmark ->
            listOf(landmark.frontAsset, landmark.backAsset).forEach { asset ->
                val info = readWebp(File("src/main/assets/$asset"))
                assertEquals("$asset width", 1024, info.width)
                assertEquals("$asset height", 1024, info.height)
                assertTrue("$asset lost its transparent background", info.hasAlpha)
            }
        }
    }

    @Test
    fun filesAreAReasonableSizeForAPhone() {
        dir.listFiles().orEmpty().forEach {
            assertTrue("${it.name} is ${it.length() / 1024} KB", it.length() in 20_000..600_000)
        }
    }
}
