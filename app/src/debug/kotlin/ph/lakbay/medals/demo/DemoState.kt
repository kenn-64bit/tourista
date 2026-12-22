package ph.lakbay.medals.demo

import ph.lakbay.core.ClaimStatus
import java.net.URLDecoder
import java.net.URLEncoder

/** Where the demo pretends the phone is when a scan is made (so the app can be tried away from a landmark). */
enum class DemoLocation(
    val label: String,
) {
    AT_LANDMARK("At the landmark (10 m away)"),
    DEVICE("This phone's real location"),
    MANILA("In Manila"),
    NONE("No location"),
    MOCKED("Mock location app on"),
    WEAK("Weak GPS (500 m accuracy)"),
}

class DemoAccount(
    val userId: String,
    val email: String,
    var password: String,
    val displayName: String,
    var confirmed: Boolean,
    val admin: Boolean,
)

/** Everything the demo remembers. Saved as plain text lines, so it needs no JSON library and is easy to test. */
class DemoState {
    val accounts = mutableListOf<DemoAccount>()
    var signedInUserId: String? = null

    /** userId -> landmark id -> time earned (ms). */
    val earned = mutableMapOf<String, MutableMap<String, Long>>()
    val landmarkEnabled = mutableMapOf<String, Boolean>()
    val regionEnabled = mutableMapOf<String, Boolean>()
    val revokedLandmarks = mutableSetOf<String>()

    /** userId -> times of recent tries (ms). */
    val attempts = mutableMapOf<String, MutableList<Long>>()
    var location = DemoLocation.AT_LANDMARK
    var forcedStatus: ClaimStatus? = null

    fun serialize(): String {
        val lines = mutableListOf(VERSION)
        accounts.forEach {
            lines +=
                row(
                    "acct",
                    it.userId,
                    it.email,
                    it.password,
                    it.displayName,
                    it.confirmed.toString(),
                    it.admin.toString(),
                )
        }
        signedInUserId?.let { lines += row("signed", it) }
        earned.forEach { (user, map) ->
            map.forEach { (landmark, at) ->
                lines +=
                    row("earned", user, landmark, at.toString())
            }
        }
        landmarkEnabled.forEach { (id, on) -> lines += row("lon", id, on.toString()) }
        regionEnabled.forEach { (id, on) -> lines += row("ron", id, on.toString()) }
        revokedLandmarks.forEach { lines += row("revoked", it) }
        attempts.forEach { (user, times) -> times.forEach { lines += row("try", user, it.toString()) } }
        lines += row("loc", location.name)
        forcedStatus?.let { lines += row("forced", it.name) }
        return lines.joinToString("\n")
    }

    companion object {
        private const val VERSION = "lakbay-demo-1"
        const val DEMO_USER_ID = "00000000-0000-4000-8000-0000000000d1"
        const val DEMO_ADMIN_ID = "00000000-0000-4000-8000-0000000000a1"

        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

        private fun dec(s: String) = URLDecoder.decode(s, "UTF-8")

        private fun row(vararg fields: String) = fields.joinToString("|") { enc(it) }

        /** The starting data: one collector and one admin, both confirmed, nothing earned. */
        fun fresh(): DemoState =
            DemoState().apply {
                accounts += DemoAccount(DEMO_USER_ID, "demo@lakbay.test", "password123", "Demo Collector", true, false)
                accounts += DemoAccount(DEMO_ADMIN_ID, "admin@lakbay.test", "password123", "Demo Admin", true, true)
            }

        /** Reads saved text. Anything unreadable gives the starting data again, never a crash. */
        fun deserialize(text: String): DemoState {
            val lines = text.lines()
            if (lines.firstOrNull() != VERSION) return fresh()
            val s = DemoState()
            return try {
                lines.drop(1).filter { it.isNotBlank() }.forEach { line ->
                    val f = line.split("|").map { dec(it) }
                    when (f[0]) {
                        "acct" -> s.accounts += DemoAccount(f[1], f[2], f[3], f[4], f[5].toBoolean(), f[6].toBoolean())
                        "signed" -> s.signedInUserId = f[1]
                        "earned" -> s.earned.getOrPut(f[1]) { mutableMapOf() }[f[2]] = f[3].toLong()
                        "lon" -> s.landmarkEnabled[f[1]] = f[2].toBoolean()
                        "ron" -> s.regionEnabled[f[1]] = f[2].toBoolean()
                        "revoked" -> s.revokedLandmarks += f[1]
                        "try" -> s.attempts.getOrPut(f[1]) { mutableListOf() } += f[2].toLong()
                        "loc" -> s.location = DemoLocation.valueOf(f[1])
                        "forced" -> s.forcedStatus = ClaimStatus.valueOf(f[1])
                    }
                }
                s
            } catch (e: IllegalArgumentException) {
                fresh()
            } catch (e: IndexOutOfBoundsException) {
                fresh()
            }
        }
    }
}
