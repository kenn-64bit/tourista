package ph.lakbay.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ClaimRulesTest {
    private val lat = 14.0953
    private val lng = 120.9377

    private fun fixAt(metres: Double) = Fix(lat + Math.toDegrees(metres / Geo.EARTH_RADIUS_METRES), lng, 5.0, false)

    private val good = fixAt(10.0)

    private fun input(
        attempts: Int = 0,
        qr: QrCheck = QrCheck.VALID,
        earned: Boolean = false,
        open: Boolean = true,
        age: CodeAge = CodeAge.WITHIN,
        fix: Fix? = good,
    ) = ClaimInput(attempts, qr, earned, open, age, lat, lng, 300, fix)

    private fun status(i: ClaimInput) = ClaimRules.decide(i).status

    @Test
    fun everyStatusIsReachable() {
        assertEquals(ClaimStatus.RATE_LIMITED, status(input(attempts = 12)))
        assertEquals(ClaimStatus.INVALID, status(input(qr = QrCheck.INVALID)))
        assertEquals(ClaimStatus.ALREADY_EARNED, status(input(earned = true)))
        assertEquals(ClaimStatus.CLOSED, status(input(open = false)))
        assertEquals(ClaimStatus.EXPIRED, status(input(age = CodeAge.OUTSIDE)))
        assertEquals(ClaimStatus.NO_LOCATION, status(input(fix = null)))
        assertEquals(ClaimStatus.MOCK_LOCATION, status(input(fix = good.copy(mocked = true))))
        assertEquals(ClaimStatus.WEAK_LOCATION, status(input(fix = good.copy(accuracyMetres = 151.0))))
        assertEquals(ClaimStatus.TOO_FAR, status(input(fix = fixAt(5_000.0))))
        assertEquals(ClaimStatus.AWARDED, status(input()))
    }

    @Test
    fun twelveTriesInTheLastMinuteIsTheLimit() {
        assertEquals(ClaimStatus.AWARDED, status(input(attempts = 11)))
        assertEquals(ClaimStatus.RATE_LIMITED, status(input(attempts = 12)))
        assertEquals(ClaimStatus.RATE_LIMITED, status(input(attempts = 500)))
    }

    @Test
    fun earlyRefusalsCarryNoDistanceAndPositionOnesDo() {
        assertNull(ClaimRules.decide(input(earned = true)).distanceMetres)
        assertNull(ClaimRules.decide(input(fix = null)).distanceMetres)
        assertEquals(10.0, ClaimRules.decide(input()).distanceMetres!!, 0.01)
    }

    /** The table of spec section 7, as ordered rules. The first rule that matches wins. */
    private fun expected(
        i: ClaimInput,
        position: ClaimStatus,
    ): ClaimStatus =
        listOf(
            (i.attemptsInLastMinute >= 12) to ClaimStatus.RATE_LIMITED,
            (i.qr == QrCheck.INVALID) to ClaimStatus.INVALID,
            i.alreadyEarned to ClaimStatus.ALREADY_EARNED,
            !i.landmarkOpen to ClaimStatus.CLOSED,
            (i.codeAge == CodeAge.OUTSIDE) to ClaimStatus.EXPIRED,
            true to position,
        ).first { it.first }.second

    @Test
    fun firstMatchWinsForEveryCombination() {
        val positions =
            mapOf(
                null to ClaimStatus.NO_LOCATION,
                good.copy(mocked = true) to ClaimStatus.MOCK_LOCATION,
                good.copy(accuracyMetres = 200.0) to ClaimStatus.WEAK_LOCATION,
                fixAt(5_000.0) to ClaimStatus.TOO_FAR,
                good to ClaimStatus.AWARDED,
            )
        var combos = 0
        for (attempts in listOf(0, 11, 12, 50)) {
            for (qr in QrCheck.entries) {
                for (earned in listOf(false, true)) {
                    for (open in listOf(false, true)) {
                        for (age in CodeAge.entries) {
                            for ((fix, position) in positions) {
                                val i = input(attempts, qr, earned, open, age, fix)
                                assertEquals("$i", expected(i, position), status(i))
                                combos++
                            }
                        }
                    }
                }
            }
        }
        assertEquals(4 * 2 * 2 * 2 * 2 * 5, combos)
    }

    @Test
    fun statusOrderAndWireNamesMatchSpecSection7() {
        val spec = File("../LAKBAY_FINAL.md").readText()
        val table = spec.substringAfter("## 7. Claim rules").substringBefore("Every try except")
        val wires = Regex("""\| `(\w+)` \|""").findAll(table).map { it.groupValues[1] }.toList()
        assertEquals(10, wires.size)
        assertEquals(wires, ClaimStatus.entries.map { it.wire })
    }

    @Test
    fun wireNamesRoundTripAndUnknownTextIsNull() {
        ClaimStatus.entries.forEach { assertEquals(it, ClaimStatus.fromWire(it.wire)) }
        assertNull(ClaimStatus.fromWire("Awarded"))
        assertNull(ClaimStatus.fromWire(""))
        assertTrue(
            ClaimStatus.entries
                .map { it.wire }
                .toSet()
                .size == ClaimStatus.entries.size,
        )
    }
}
