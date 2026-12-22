package ph.lakbay.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Section 6 test vector, plus extra vectors computed independently with Python's hmac module. */
class QrSpecVectorTest {
    private val secretHex = "00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff"
    private val station = "11111111-2222-3333-4444-555555555555"
    private val timeMs = 1_790_000_000_000L
    private val changing = "LKB1.$station.119333333.NdegPtWFrXfE1TyLsmSQpQ"
    private val printed = "LKP1.$station.oEbw0oFVUmjUJThPlT3UOQ"

    private fun secret(hex: String) = ByteArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    private val signer = QrSigner(secret(secretHex))

    @Test
    fun reproducesTheChangingCodeFromSpecSection6() {
        assertEquals(changing, signer.changing(station, timeMs))
    }

    @Test
    fun reproducesThePrintedCodeFromSpecSection6() {
        assertEquals(printed, signer.printed(station))
    }

    @Test
    fun windowForTheVectorTimeIs119333333() {
        assertEquals(119_333_333L, QrWindow.of(timeMs))
    }

    @Test
    fun signaturesAreTwentyTwoUrlSafeCharactersWithoutPadding() {
        listOf(changing, printed).forEach {
            val sig = it.substringAfterLast('.')
            assertEquals(22, sig.length)
            assertTrue(sig.matches(Regex("[A-Za-z0-9_-]{22}")))
        }
    }

    @Test
    fun theVectorCodesVerify() {
        assertEquals(QrCode.Changing(station, 119_333_333L, "NdegPtWFrXfE1TyLsmSQpQ"), signer.verify(changing))
        assertEquals(QrCode.Printed(station, "oEbw0oFVUmjUJThPlT3UOQ"), signer.verify(printed))
    }

    @Test
    fun theVectorInTheTestMatchesTheSpecDocument() {
        val spec = File("../LAKBAY_FINAL.md").readText()
        val block = spec.substringAfter("Test vector:").substringAfter("```").substringBefore("```")
        assertTrue(block.contains(secretHex))
        assertTrue(block.contains(station))
        assertTrue(block.contains(timeMs.toString()))
        assertTrue(block.contains(changing))
        assertTrue(block.contains(printed))
    }

    @Test
    fun wrongSecretDoesNotVerify() {
        val other = QrSigner(ByteArray(32) { 1 })
        assertNull(other.verify(changing))
        assertNull(other.verify(printed))
    }

    // k | station | time (ms) | changing code | printed code. Secret k is bytes ((i * (k + 3) + k) and 0xFF).
    private val python =
        listOf(
            "1|11111111-2222-3333-4444-555555555555|1790000000000|" +
                "LKB1.11111111-2222-3333-4444-555555555555.119333333._CTVf5Lhju-xRvxb8_pRZw|" +
                "LKP1.11111111-2222-3333-4444-555555555555.RG_9v8CVcI0j9BtWaFRczA",
            "2|0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d|1000000000000|" +
                "LKB1.0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d.66666666.OIhal0Yx86rRGOBK4oZT9A|" +
                "LKP1.0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d.q83b2ysB9zd1vIJyHncGNg",
            "3|ffffffff-ffff-4fff-bfff-ffffffffffff|1999999999999|" +
                "LKB1.ffffffff-ffff-4fff-bfff-ffffffffffff.133333333.ES5TGymx8HeMUzxTh2yLgQ|" +
                "LKP1.ffffffff-ffff-4fff-bfff-ffffffffffff.Mg77KQkteX-68klk8Hw1Tg",
            "4|00000000-0000-0000-0000-000000000000|1790000014999|" +
                "LKB1.00000000-0000-0000-0000-000000000000.119333334.TrijCgTG-KkiF-LHr9D-FQ|" +
                "LKP1.00000000-0000-0000-0000-000000000000.3x9DCP-Z5YxZa6N4T4CPqA",
            "5|9d1c2b3a-aaaa-bbbb-cccc-123456789abc|0|" +
                "LKB1.9d1c2b3a-aaaa-bbbb-cccc-123456789abc.0.0K1f9LAr8yac59_5FmOV3g|" +
                "LKP1.9d1c2b3a-aaaa-bbbb-cccc-123456789abc.V-nrR7-NT7La_eyCg7HgsQ",
        )

    @Test
    fun matchesCodesComputedIndependentlyByPython() {
        assertEquals(5, python.size)
        python.forEach { row ->
            val (k, st, time, wantChanging, wantPrinted) = row.split("|")
            val s = QrSigner(ByteArray(32) { ((it * (k.toInt() + 3) + k.toInt()) and 0xFF).toByte() })
            assertEquals(wantChanging, s.changing(st, time.toLong()))
            assertEquals(wantPrinted, s.printed(st))
            assertNotNull(s.verify(wantChanging))
            assertNotNull(s.verify(wantPrinted))
        }
    }
}
