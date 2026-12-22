package ph.lakbay.medals

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.Base64

/**
 * Pins each medal file to its landmark (SHA-256 of the file, written in base64), so a swapped, replaced or re-exported image fails loudly.
 * The values come from tools/medals/convert_medals.py, which checks each front's field colour against the spec.
 * Changing the artwork on purpose means updating these fingerprints, which needs the owner's approval.
 */
class MedalFingerprintTest {
    private val expected =
        mapOf(
            "aguinaldo-shrine-back.webp" to "tUyLZR1HTk5gJSpO0pjykKyTHotsW4poaMLWv4S9Qzg=",
            "aguinaldo-shrine.webp" to "XvWPRvz4jTYD8MYeuwzqGiIVhS8im3cXxh+HLjFhXn8=",
            "balite-falls-back.webp" to "9MgV+v26LYZT3VRhJ2OC1Me0BfC9Xvek/s3Es0qcWXA=",
            "balite-falls.webp" to "P9Ef2k1ZFWVschRDvLkRHSwoXkNpBUHmT3KvKAwj1lU=",
            "bonifacio-trial-house-back.webp" to "V/DwN4eTFH6U2bkhcIuGGN1nnsdU1/hoqM1lEjvizAg=",
            "bonifacio-trial-house.webp" to "5GsWZmRpkKJ8UGcrn7oSZSMS8acmpBYO6kwJ/psFju8=",
            "corregidor-back.webp" to "YZi8WC4t6axachOhrY4k4H5SITr19AVW4DhSL30OSqg=",
            "corregidor.webp" to "HdF9BVz2aRGEs0BI6Tj5mPTeQxgnTFBualzYEqYnPAQ=",
            "katungkulan-beach-back.webp" to "s6voA3yAh+H3wQgbnN1xzJHdBUbjEbAkijcyxICyK98=",
            "katungkulan-beach.webp" to "YUspjeycZ06RMruf2owMXw6tmjPyxT8vVsY7zI7nL0c=",
            "kaybiang-tunnel-back.webp" to "krhhhosEle6dZf9ju66xp4YmncmmR7OpDEN9GztVegw=",
            "kaybiang-tunnel.webp" to "0F8E6quxqV5bCgWGCcl9smxjWGXvoOpQZ3giRZ+Q52o=",
            "peoples-park-back.webp" to "hGlXghATXm5h5JS6Ajx5nocm78CMGJax9sSrrZ2XFdI=",
            "peoples-park.webp" to "SFN3eqWhMl/HgYmSqVc8rOAl2dx6X1t0Es1FewZibCk=",
            "pico-de-loro-back.webp" to "79eLEs4/oBrOQIQypUQp4KFmUPjfFW/3u1AAAbQP4qw=",
            "pico-de-loro.webp" to "T95oWzjbckaYwXR3wZA5ibD8l88nZzBodjKTIiam3qQ=",
            "sky-ranch-back.webp" to "/QExw/iyPU8DLwDFBWjGnNoADlFuN9w3ZTMONJdDb0c=",
            "sky-ranch.webp" to "2W9XZ1fXXSSjPqicI+o11mlaPjfEMiNVeTfUbHPO/7s=",
            "tagaytay-picnic-grove-back.webp" to "Rgktw1WPB2+6RCp21BLYGPHP2/1yULhgkFlpzZtS8Dk=",
            "tagaytay-picnic-grove.webp" to "1y0+NVKJabwQDARlASWbwT4kTTBOceShbJ6J+26HBLY=",
        )

    private fun sha256(file: File): String =
        Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(file.readBytes()))

    @Test
    fun everyMedalFileIsTheExpectedImage() {
        val actual =
            File("src/main/assets/medals")
                .listFiles()
                .orEmpty()
                .associate { it.name to sha256(it) }
        assertEquals(expected.toSortedMap(), actual.toSortedMap())
    }
}
