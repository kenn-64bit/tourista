package ph.lakbay.core.auth

import ph.lakbay.core.api.Credentials

/**
 * The field rules of design section 6.1, for the phone's screens only. Each returns the message to show, or null
 * when the field is valid. The server repeats every check that matters.
 */
object FormRules {
    private val COMPLETE_EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$")

    fun nameProblem(name: String): String? {
        val trimmed = name.trim()
        return when {
            trimmed.isEmpty() -> "Enter your name"
            trimmed.length > AuthFlow.MAX_NAME_LENGTH -> "Names can be up to ${AuthFlow.MAX_NAME_LENGTH} characters"
            else -> null
        }
    }

    fun emailProblem(email: String): String? {
        val text = email.trim()
        val at = text.indexOf('@')
        return when {
            text.isEmpty() -> {
                "Enter your email"
            }

            at <= 0 -> {
                "Add the name and @ sign, like name@email.com"
            }

            !COMPLETE_EMAIL.matches(text) || !Credentials.isPlausibleEmail(text) -> {
                "Finish the address after the @, like name@email.com"
            }

            else -> {
                null
            }
        }
    }

    fun longEnough(password: String): Boolean = Credentials.isAcceptablePassword(password)

    fun hasNumber(password: String): Boolean = password.any { it in '0'..'9' }

    /** A new password needs 8 characters and a number. */
    fun acceptableNewPassword(password: String): Boolean = longEnough(password) && hasNumber(password)

    /** Email codes are 6 to 10 digits, possibly pasted with spaces. */
    fun codeReady(code: String): Boolean {
        val digits = code.filterNot { it.isWhitespace() }
        return digits.length in 6..10 && digits.all { it in '0'..'9' }
    }

    /** Whether what was typed to confirm a deletion is the username, ignoring capitals and outer spaces. */
    fun sameName(
        typed: String,
        name: String,
    ): Boolean = name.isNotBlank() && typed.trim().equals(name.trim(), ignoreCase = true)
}
