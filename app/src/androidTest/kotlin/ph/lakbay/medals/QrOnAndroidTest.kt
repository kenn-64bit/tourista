package ph.lakbay.medals

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import ph.lakbay.core.ClaimStatus
import ph.lakbay.core.Fix
import ph.lakbay.core.Geo
import ph.lakbay.core.LandmarkCatalogue
import ph.lakbay.core.LocationRules
import ph.lakbay.core.QrCode
import ph.lakbay.core.QrSigner
import ph.lakbay.core.QrWindow

/** Runs the shared rules on the Android runtime (its own HMAC and Base64), not just on the desktop JVM. */
@RunWith(AndroidJUnit4::class)
class QrOnAndroidTest {
    private val station = "11111111-2222-3333-4444-555555555555"

    // The published test-vector secret: the bytes 00 11 22 ... ee ff, written twice (spec section 6).
    private val signer = QrSigner(ByteArray(32) { ((it % 16) * 0x11).toByte() })

    @Test
    fun reproducesTheSpecSection6VectorOnAndroid() {
        assertEquals(
            "LKB1.$station.119333333.NdegPtWFrXfE1TyLsmSQpQ",
            signer.changing(station, 1_790_000_000_000L),
        )
        assertEquals("LKP1.$station.oEbw0oFVUmjUJThPlT3UOQ", signer.printed(station))
        assertEquals(119_333_333L, QrWindow.of(1_790_000_000_000L))
    }

    @Test
    fun verifiesTheVectorAndRefusesAnEditedCodeOnAndroid() {
        val code = signer.printed(station)
        assertTrue(signer.verify(code) is QrCode.Printed)
        assertNull(signer.verify(code.dropLast(1) + "A"))
    }

    @Test
    fun distanceAndLocationRulesWorkOnAndroid() {
        assertEquals(19_073.8837, Geo.distanceMetres(14.5995, 120.9842, 14.4451, 120.9070), 0.001)
        val sky = LandmarkCatalogue.byId("sky-ranch")!!
        val manila = Fix(14.5995, 120.9842, 8.0, false)
        val out = LocationRules.check(sky.latitude, sky.longitude, sky.radiusMetres, manila)
        assertEquals(ClaimStatus.TOO_FAR, out.status)
    }
}
