package ph.lakbay.station.data

import android.content.Context
import ph.lakbay.core.station.PairedStation
import ph.lakbay.platform.SecureStore

/** What the tablet keeps: who it is, its secret, and the hash of the staff PIN. All of it is encrypted. */
data class StoredStation(
    val station: PairedStation,
    val pinSalt: String,
    val pinHash: String,
)

class StationStore(
    context: Context,
) {
    private val store = SecureStore(context, "station")

    fun load(): StoredStation? {
        val parts = (store.get(KEY) ?: return null).split(SEPARATOR)
        if (parts.size != FIELDS) return null
        return StoredStation(PairedStation(parts[0], parts[1], parts[2], parts[3]), parts[4], parts[5])
    }

    fun save(stored: StoredStation) {
        val s = stored.station
        store.put(
            KEY,
            listOf(
                s.stationId,
                s.landmarkId,
                s.landmarkName,
                s.secretHex,
                stored.pinSalt,
                stored.pinHash,
            ).joinToString(SEPARATOR),
        )
    }

    /** Disconnect: the secret and the PIN are gone from this tablet. */
    fun clear() = store.clear()

    private companion object {
        const val KEY = "paired"
        const val SEPARATOR = "\u0000"
        const val FIELDS = 6
    }
}
