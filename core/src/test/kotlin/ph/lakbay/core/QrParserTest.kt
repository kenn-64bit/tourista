package ph.lakbay.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrParserTest {
    private val st = "11111111-2222-3333-4444-555555555555"
    private val sig = "NdegPtWFrXfE1TyLsmSQpQ"

    @Test
    fun parsesAChangingCodeAndKeepsItsExactText() {
        val code = QrParser.parse("LKB1.$st.119333333.$sig") as QrCode.Changing
        assertEquals(st, code.stationId)
        assertEquals(119_333_333L, code.window)
        assertEquals(sig, code.signature)
        assertEquals("LKB1.$st.119333333.$sig", code.text)
        assertEquals("LKB1.$st.119333333", code.signedText)
    }

    @Test
    fun parsesAPrintedCode() {
        val code = QrParser.parse("LKP1.$st.$sig") as QrCode.Printed
        assertEquals(st, code.stationId)
        assertEquals("LKP1.$st.$sig", code.text)
        assertEquals("LKP1.$st", code.signedText)
    }

    @Test
    fun windowZeroIsAllowed() {
        assertEquals(0L, (QrParser.parse("LKB1.$st.0.$sig") as QrCode.Changing).window)
    }

    @Test
    fun refusesEverythingThatIsNotExactlyACode() {
        val bad =
            listOf(
                "",
                " ",
                "hello",
                "https://example.com/LKB1.$st.1.$sig",
                "LKB1.$st.1",
                "LKB1.$st.1.$sig.extra",
                "LKB1.$st.1.${sig}x",
                "LKB1.$st.1.${sig.dropLast(1)}",
                "LKB2.$st.1.$sig",
                "lkb1.$st.1.$sig",
                "LKP1.$st.1.$sig",
                "LKB1.$st.$sig",
                " LKB1.$st.1.$sig",
                "LKB1.$st.1.$sig ",
                "LKB1.$st.1.$sig\n",
                "LKB1.0A1B2C3D-4E5F-6A7B-8C9D-0E1F2A3B4C5D.1.$sig",
                "LKB1.${st.replace("-", "")}.1.$sig",
                "LKB1.${st.dropLast(1)}.1.$sig",
                "LKB1.$st.01.$sig",
                "LKB1.$st.+1.$sig",
                "LKB1.$st.-1.$sig",
                "LKB1.$st.1e3.$sig",
                "LKB1.$st..$sig",
                "LKB1.$st.1.${sig.dropLast(1)}=",
                "LKB1.$st.1.${sig.dropLast(1)}+",
                "LKB1.$st.1.${sig.dropLast(1)}/",
                "LKB1.$st.1.${sig.dropLast(1)}\u00e9",
                "LKB1.$st.1234567890123456.$sig",
                "LKP1.$st.",
                "LKP1..$sig",
                "LKP1.$st.$sig.",
            )
        bad.forEachIndexed { i, text ->
            assertNull("entry $i should be refused: ${text.toList()}", QrParser.parse(text))
        }
    }

    @Test
    fun theAppOnlyFiltersOnThePrefix() {
        assertTrue(QrParser.looksLikeLakbay("LKB1.garbage"))
        assertTrue(QrParser.looksLikeLakbay("LKP1.garbage"))
        assertFalse(QrParser.looksLikeLakbay("https://example.com"))
        assertFalse(QrParser.looksLikeLakbay("LKB1"))
        assertFalse(QrParser.looksLikeLakbay(""))
    }

    @Test
    fun upperCaseLettersAreRefusedInEveryGroupOfTheStationId() {
        val station = "0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d"
        val groups = station.split("-")
        groups.indices.forEach { g ->
            val edited = groups.mapIndexed { i, s -> if (i == g) s.uppercase() else s }.joinToString("-")
            assertNull("group $g", QrParser.parse("LKB1.$edited.1.$sig"))
            assertNull("group $g printed", QrParser.parse("LKP1.$edited.$sig"))
        }
        assertEquals(station, QrParser.parse("LKP1.$station.$sig")?.stationId)
    }

    @Test
    fun everyCharacterOfTheStationIdMustBeLowerCaseHexOrADash() {
        val station = "0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d"
        station.indices.forEach { i ->
            listOf('g', 'G', 'z', ' ', '.', '/', 'x').forEach { bad ->
                val edited = station.substring(0, i) + bad + station.substring(i + 1)
                assertNull("char $i -> '$bad'", QrParser.parse("LKP1.$edited.$sig"))
            }
        }
    }
}
