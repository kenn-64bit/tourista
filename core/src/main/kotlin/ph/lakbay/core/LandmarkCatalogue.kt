package ph.lakbay.core

/** The shape of a medal's frame. */
enum class MedalShape { ROUND, HEXAGON }

/** A region that can be switched on or off as a whole (spec section 3, on/off rules). */
data class Region(
    val id: String,
    val name: String,
)

/**
 * One landmark and its medal (spec sections 3 and 4).
 * The [id] is also the medal's file name in the app. Names, ids and colours are exact and must not change.
 */
data class Landmark(
    val number: Int,
    val id: String,
    val regionId: String,
    val name: String,
    val town: String,
    val description: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMetres: Int,
    val shape: MedalShape,
    /** Medal field colour as 0xRRGGBB. Also drives the scan animation. */
    val fieldColorRgb: Int,
) {
    val fieldColorHex: String get() = "#%06X".format(fieldColorRgb)
    val frontAsset: String get() = "medals/$id.webp"
    val backAsset: String get() = "medals/$id-back.webp"
}

object LandmarkCatalogue {
    val regions: List<Region> = listOf(Region(id = "cavite", name = "Cavite"))

    val landmarks: List<Landmark> =
        listOf(
            Landmark(
                number = 1,
                id = "aguinaldo-shrine",
                regionId = "cavite",
                name = "Aguinaldo Shrine",
                town = "Kawit",
                description =
                    "The ancestral mansion of General Emilio Aguinaldo, where Philippine independence was " +
                        "declared on June 12, 1898. It is now a museum of revolutionary artifacts and antique " +
                        "furniture, and holds Aguinaldo's tomb.",
                latitude = 14.4451,
                longitude = 120.9070,
                radiusMetres = 150,
                shape = MedalShape.HEXAGON,
                fieldColorRgb = 0x5E1220,
            ),
            Landmark(
                number = 2,
                id = "tagaytay-picnic-grove",
                regionId = "cavite",
                name = "Tagaytay Ridge & Picnic Grove",
                town = "Tagaytay City",
                description =
                    "Cavite's best-known highland getaway, with cool air and wide views of Taal Lake and " +
                        "Taal Volcano. Stay for bulalo and tawilis.",
                latitude = 14.1247,
                longitude = 120.9978,
                radiusMetres = 500,
                shape = MedalShape.ROUND,
                fieldColorRgb = 0x12547A,
            ),
            Landmark(
                number = 3,
                id = "corregidor",
                regionId = "cavite",
                name = "Corregidor Island",
                town = "Cavite City",
                description =
                    "The island fortress at the mouth of Manila Bay that defended the harbor in World War II. " +
                        "Visit the Malinta Tunnel, the Mile-Long Barracks and the Pacific War Memorial.",
                latitude = 14.3882,
                longitude = 120.5906,
                radiusMetres = 3500,
                shape = MedalShape.HEXAGON,
                fieldColorRgb = 0x13233F,
            ),
            Landmark(
                number = 4,
                id = "sky-ranch",
                regionId = "cavite",
                name = "Sky Ranch Tagaytay",
                town = "Tagaytay City",
                description =
                    "A family amusement park on the Tagaytay ridge. The Sky Eye Ferris wheel looks out over " +
                        "Taal Lake.",
                latitude = 14.0953,
                longitude = 120.9377,
                radiusMetres = 300,
                shape = MedalShape.ROUND,
                fieldColorRgb = 0x5A2EA6,
            ),
            Landmark(
                number = 5,
                id = "peoples-park",
                regionId = "cavite",
                name = "People's Park in the Sky",
                town = "Tagaytay City",
                description =
                    "A hilltop park on Mount Sungay, built on the unfinished ruins of a Marcos-era " +
                        "presidential mansion, with views across Cavite, Batangas and Laguna.",
                latitude = 14.1417,
                longitude = 121.0219,
                radiusMetres = 300,
                shape = MedalShape.ROUND,
                fieldColorRgb = 0x203A68,
            ),
            Landmark(
                number = 6,
                id = "kaybiang-tunnel",
                regionId = "cavite",
                name = "Kaybiang Tunnel",
                town = "Ternate and Maragondon",
                description =
                    "A 300-meter road tunnel through Mount Palay-Palay National Park that links Cavite to " +
                        "Nasugbu, Batangas. A favorite stop on road trips and motorcycle rides.",
                latitude = 14.2342,
                longitude = 120.6341,
                radiusMetres = 400,
                shape = MedalShape.HEXAGON,
                fieldColorRgb = 0x1C1F24,
            ),
            Landmark(
                number = 7,
                id = "pico-de-loro",
                regionId = "cavite",
                name = "Mt. Pico de Loro",
                town = "Maragondon and Ternate",
                description =
                    "A well-loved hike near Metro Manila, known for its rock monolith and views of Manila Bay " +
                        "and the West Philippine Sea.",
                latitude = 14.2139,
                longitude = 120.6462,
                radiusMetres = 400,
                shape = MedalShape.HEXAGON,
                fieldColorRgb = 0x3B2347,
            ),
            Landmark(
                number = 8,
                id = "katungkulan-beach",
                regionId = "cavite",
                name = "Boracay de Cavite",
                town = "Ternate",
                description =
                    "Katungkulan Beach Resort, a quiet cove of fine gray sand inside the Gregorio Lim Marine " +
                        "Base, with a stone cliff wall and views of Corregidor Island.",
                latitude = 14.2670,
                longitude = 120.6290,
                radiusMetres = 400,
                shape = MedalShape.ROUND,
                fieldColorRgb = 0x0C6170,
            ),
            Landmark(
                number = 9,
                id = "bonifacio-trial-house",
                regionId = "cavite",
                name = "Bonifacio Trial House",
                town = "Maragondon",
                description =
                    "The preserved ancestral house where Katipunan founder Andres Bonifacio and his brother " +
                        "Procopio were tried by a military tribunal in 1897.",
                latitude = 14.2743,
                longitude = 120.7370,
                radiusMetres = 120,
                shape = MedalShape.HEXAGON,
                fieldColorRgb = 0x2F1B19,
            ),
            Landmark(
                number = 10,
                id = "balite-falls",
                regionId = "cavite",
                name = "Balite Falls",
                town = "Amadeo",
                description =
                    "A waterfall and swimming spot in the greenery of Amadeo, the town known as the Coffee " +
                        "Capital of the Philippines.",
                latitude = 14.2110,
                longitude = 120.9224,
                radiusMetres = 250,
                shape = MedalShape.ROUND,
                fieldColorRgb = 0x143F2B,
            ),
        )

    fun byId(id: String): Landmark? = landmarks.firstOrNull { it.id == id }
}
