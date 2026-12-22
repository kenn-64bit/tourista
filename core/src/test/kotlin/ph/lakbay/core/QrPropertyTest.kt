package ph.lakbay.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID
import kotlin.random.Random

/** Generated inputs with a fixed seed, so a failure can be repeated. */
class QrPropertyTest {
    private val random = Random(20261222)

    private fun randomSigner() = QrSigner(random.nextBytes(32))

    private fun randomStation() = UUID(random.nextLong(), random.nextLong()).toString()

    private fun randomTime() = random.nextLong(0, 4_102_444_800_000L)

    @Test
    fun everyMadeCodeParsesAndVerifiesAndKeepsItsFields() {
        repeat(500) {
            val signer = randomSigner()
            val station = randomStation()
            val time = randomTime()
            val changing = signer.changing(station, time)
            val printed = signer.printed(station)
            val c = signer.verify(changing) as QrCode.Changing
            assertEquals(station, c.stationId)
            assertEquals(QrWindow.of(time), c.window)
            assertEquals(changing, c.text)
            assertEquals(22, c.signature.length)
            val p = signer.verify(printed) as QrCode.Printed
            assertEquals(station, p.stationId)
            assertEquals(printed, p.text)
        }
    }

    @Test
    fun anySingleCharacterChangeMakesTheCodeInvalid() {
        val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_.:/ "
        repeat(60) {
            val signer = randomSigner()
            val station = randomStation()
            listOf(signer.changing(station, randomTime()), signer.printed(station)).forEach { code ->
                for (i in code.indices) {
                    val replacement = alphabet.filter { c -> c != code[i] }.let { s -> s[random.nextInt(s.length)] }
                    val edited = code.substring(0, i) + replacement + code.substring(i + 1)
                    assertNull("edit at $i of $code -> $edited", signer.verify(edited))
                }
                for (i in code.indices) {
                    assertNull("deleting char $i of $code", signer.verify(code.removeRange(i, i + 1)))
                }
                assertNull(signer.verify(code + "A"))
                assertNull(signer.verify("A$code"))
            }
        }
    }

    @Test
    fun differentSpellingOfTheSameSignatureBytesIsRefused() {
        // The last base64 character carries two spare bits. Another character with the same top four bits
        // decodes to the same 16 bytes, so comparing decoded bytes would accept an edited code.
        val signer = randomSigner()
        val station = randomStation()
        val code = signer.printed(station)
        val last = code.last()
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        val sameBits = alphabet.filter { it != last && alphabet.indexOf(it) / 4 == alphabet.indexOf(last) / 4 }
        assertTrue(sameBits.isNotEmpty())
        sameBits.forEach { assertNull("alias '$it' accepted", signer.verify(code.dropLast(1) + it)) }
        assertNotNull(signer.verify(code))
    }

    @Test
    fun aCodeFromOneStationNeverVerifiesForAnotherSecretOrAnotherStation() {
        repeat(200) {
            val a = randomSigner()
            val b = randomSigner()
            val station = randomStation()
            val time = randomTime()
            assertNull(b.verify(a.changing(station, time)))
            assertNull(b.verify(a.printed(station)))
            val swapped = a.changing(station, time).replace(station, randomStation())
            assertNull(a.verify(swapped))
        }
    }

    @Test
    fun theWindowIsCoveredBySignatureSoItCannotBeEditedToRefreshACode() {
        repeat(200) {
            val signer = randomSigner()
            val station = randomStation()
            val time = randomTime()
            val code = signer.changing(station, time) as String
            val parsed = signer.verify(code) as QrCode.Changing
            val fresher = "LKB1.$station.${parsed.window + 1}.${parsed.signature}"
            assertNull(signer.verify(fresher))
        }
    }

    @Test
    fun aSecretOfTheWrongSizeIsRefused() {
        listOf(0, 1, 16, 31, 33, 64).forEach {
            val failed = runCatching { QrSigner(ByteArray(it)) }.isFailure
            assertTrue("size $it", failed)
        }
    }

    @Test
    fun signingDoesNotDependOnTheCallersArrayStayingUnchanged() {
        val secret = ByteArray(32) { it.toByte() }
        val signer = QrSigner(secret)
        val before = signer.printed("11111111-2222-3333-4444-555555555555")
        secret.fill(0)
        assertEquals(before, signer.printed("11111111-2222-3333-4444-555555555555"))
    }
}
