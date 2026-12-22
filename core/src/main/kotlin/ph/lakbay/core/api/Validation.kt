package ph.lakbay.core.api

/** Time source, so the demo backend and tests can control the clock. */
fun interface Clock {
    fun nowMillis(): Long

    companion object {
        val System = Clock { java.lang.System.currentTimeMillis() }
    }
}

/** Checks done on the phone for a friendlier message. The server repeats every check that matters. */
object Credentials {
    const val MIN_PASSWORD_LENGTH = 8

    /** Passwords need 8 or more characters (spec section 5). */
    fun isAcceptablePassword(password: String): Boolean = password.length >= MIN_PASSWORD_LENGTH

    /** A loose shape check only: something, an at sign, a dot in the domain, no spaces. */
    fun isPlausibleEmail(email: String): Boolean = EMAIL.matches(email.trim())

    fun normaliseEmail(email: String): String = email.trim().lowercase()

    private val EMAIL = Regex("[^@\\s]+@[^@\\s.]+(\\.[^@\\s.]+)+")
}
