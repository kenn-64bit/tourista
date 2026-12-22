package ph.lakbay.core.station

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.lakbay.core.QrCode
import ph.lakbay.core.QrParser
import ph.lakbay.core.QrSigner
import ph.lakbay.core.QrWindow
import ph.lakbay.core.api.ApiError

class StationTest {
    private val secret = ByteArray(QrSigner.SECRET_BYTES) { ((it % 16) * 0x11).toByte() }
    private val stationId = "11111111-2222-3333-4444-555555555555"
    private val paired = PairedStation(stationId, "sky-ranch", "Sky Ranch Tagaytay", Hex.encode(secret))

    @Test
    fun hexRoundTrips() {
        assertEquals(Hex.encode(secret), Hex.encode(Hex.decode(Hex.encode(secret))))
        assertEquals(64, Hex.encode(secret).length)
    }

    @Test
    fun hexRefusesBadText() {
        assertThrows(IllegalArgumentException::class.java) { Hex.decode("abc") }
        assertThrows(IllegalArgumentException::class.java) { Hex.decode("zz") }
    }

    @Test
    fun tabletCodeIsAValidSignedCodeForItsWindow() {
        val now = 1_790_000_000_000L
        val text = StationCodes(paired).codeAt(now)
        val code = QrSigner(secret).verify(text)
        assertNotNull(code)
        assertEquals(stationId, code!!.stationId)
        assertTrue(text.startsWith("LKB1."))
        assertEquals(QrWindow.of(now), (QrParser.parse(text) as QrCode.Changing).window)
    }

    @Test
    fun codeChangesEveryFifteenSecondsAndNotBefore() {
        val codes = StationCodes(paired)
        val start = 15_000L * 1000
        assertEquals(codes.codeAt(start), codes.codeAt(start + 14_999))
        assertNotEquals(codes.codeAt(start), codes.codeAt(start + 15_000))
    }

    @Test
    fun countdownIsBetweenOneAndFifteenThousand() {
        assertEquals(15_000L, StationCodes.millisToNextCode(30_000L))
        assertEquals(1L, StationCodes.millisToNextCode(44_999L))
        assertEquals(1L, StationCodes.millisToNextCode(-1L))
    }

    @Test
    fun aWrongSecretMakesACodeTheServerWouldRefuse() {
        val other = ByteArray(QrSigner.SECRET_BYTES) { 7 }
        val text = StationCodes(paired).codeAt(1_790_000_000_000L)
        assertNull(QrSigner(other).verify(text))
    }

    @Test
    fun clockOffsetUsesTheMidpointOfTheRequest() {
        val clock = StationClock.fromServer(serverMillis = 10_000L, localBefore = 1_000L, localAfter = 1_200L)
        assertEquals(10_000L - 1_100L, clock.offsetMillis)
        assertEquals(10_100L, clock.now(1_200L))
        assertEquals(500L, StationClock().now(500L))
    }

    @Test
    fun pinNeedsFourToEightDigits() {
        assertTrue(StationPin.isValid("1234"))
        assertTrue(StationPin.isValid("12345678"))
        assertFalse(StationPin.isValid("123"))
        assertFalse(StationPin.isValid("123456789"))
        assertFalse(StationPin.isValid("12a4"))
        assertFalse(StationPin.isValid(""))
    }

    @Test
    fun pinIsStoredAsASaltedHash() {
        val salt = StationPin.newSalt()
        val hash = StationPin.hash("2468", salt)
        assertFalse(hash.contains("2468"))
        assertTrue(StationPin.matches("2468", salt, hash))
        assertFalse(StationPin.matches("2469", salt, hash))
        assertFalse(StationPin.matches("24", salt, hash))
        assertNotEquals(hash, StationPin.hash("2468", StationPin.newSalt()))
    }

    @Test
    fun gateShutsAfterFiveWrongTriesThenOpens() {
        val gate = PinGate(maxTries = 5, lockMillis = 30_000L)
        repeat(4) { gate.recordWrong(1_000L) }
        assertEquals(0L, gate.waitMillis(1_000L))
        gate.recordWrong(1_000L)
        assertEquals(30_000L, gate.waitMillis(1_000L))
        assertEquals(1L, gate.waitMillis(30_999L))
        assertEquals(0L, gate.waitMillis(31_000L))
    }

    @Test
    fun aRightPinClearsTheCount() {
        val gate = PinGate(maxTries = 2, lockMillis = 10L)
        gate.recordWrong(0L)
        gate.recordRight()
        gate.recordWrong(0L)
        assertEquals(0L, gate.waitMillis(0L))
    }

    @Test
    fun pairingCodeIgnoresCaseSpacesAndDashes() {
        assertEquals("ABCD2345", PairingCode.normalise(" abcd-2345 "))
        assertTrue(PairingCode.isPlausible("abcd-2345"))
        assertFalse(PairingCode.isPlausible("abcd-23"))
    }

    @Test
    fun everyPairingErrorHasASentence() {
        for (error in ApiError.entries) {
            assertTrue(StationMessages.forPairing(error).endsWith("."))
        }
    }
}
