package ph.lakbay.core.station

/** Lower-case hex, the form the server uses for a station secret. */
object Hex {
    private const val DIGITS = "0123456789abcdef"

    fun encode(bytes: ByteArray): String =
        buildString(bytes.size * 2) {
            for (b in bytes) {
                append(DIGITS[(b.toInt() shr 4) and 0xF])
                append(DIGITS[b.toInt() and 0xF])
            }
        }

    /** Throws [IllegalArgumentException] for odd length or a character that is not a hex digit. */
    fun decode(text: String): ByteArray {
        require(text.length % 2 == 0) { "Hex text has an odd length" }
        return ByteArray(text.length / 2) { i ->
            val high = Character.digit(text[2 * i], 16)
            val low = Character.digit(text[2 * i + 1], 16)
            require(high >= 0 && low >= 0) { "Not a hex digit" }
            ((high shl 4) or low).toByte()
        }
    }
}
