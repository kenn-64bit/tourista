package ph.lakbay.medals.ui.map

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.json.JSONArray
import org.json.JSONObject
import ph.lakbay.medals.ui.theme.MapColors

private const val TILES = "https://tiles.openfreemap.org/planet"
private const val GLYPHS = "https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf"
private const val SOURCE = "openmaptiles"

/** The map in the design's colors, drawn from OpenFreeMap's tiles. One style for each mode. */
fun mapStyleJson(colors: MapColors): String {
    val layers =
        JSONArray()
            .put(layer("land", "background").put("paint", JSONObject().put("background-color", colors.land.css())))
            .put(
                tileLayer("water", "fill", "water")
                    .put("paint", JSONObject().put("fill-color", colors.water.css())),
            ).put(
                line("waterway", "waterway", colors.water, width = 1.2),
            ).put(
                line("road-minor", "transportation", colors.roadMinor, width = 0.8)
                    .put("minzoom", 11)
                    .put("filter", classIn("minor", "service", "tertiary")),
            ).put(
                line("road-major", "transportation", colors.road, width = 1.4)
                    .put("filter", classIn("motorway", "trunk", "primary", "secondary")),
            ).put(
                line("boundary", "boundary", colors.boundary, width = 1.0)
                    .put(
                        "filter",
                        JSONArray("""["all",[">=",["get","admin_level"],4],["<=",["get","admin_level"],6]]"""),
                    ).also { it.getJSONObject("paint").put("line-dasharray", JSONArray("[3,3]")) },
            ).put(places("place-town", colors, size = 14, font = "Noto Sans Regular", "town", "village"))
            .put(places("place-city", colors, size = 16, font = "Noto Sans Bold", "city"))
    return JSONObject()
        .put("version", 8)
        .put("glyphs", GLYPHS)
        .put("sources", JSONObject().put(SOURCE, JSONObject().put("type", "vector").put("url", TILES)))
        .put("layers", layers)
        .toString()
}

private fun Color.css(): String {
    val argb = toArgb()
    return "rgba(${argb shr 16 and 0xFF},${argb shr 8 and 0xFF},${argb and 0xFF},$alpha)"
}

private fun layer(
    id: String,
    type: String,
) = JSONObject().put("id", id).put("type", type)

private fun tileLayer(
    id: String,
    type: String,
    from: String,
) = layer(id, type).put("source", SOURCE).put("source-layer", from)

private fun line(
    id: String,
    from: String,
    color: Color,
    width: Double,
) = tileLayer(id, "line", from)
    .put("paint", JSONObject().put("line-color", color.css()).put("line-width", width))

private fun classIn(vararg classes: String) =
    JSONArray()
        .put("match")
        .put(JSONArray().put("get").put("class"))
        .put(JSONArray(classes.toList()))
        .put(true)
        .put(false)

private fun places(
    id: String,
    colors: MapColors,
    size: Int,
    font: String,
    vararg classes: String,
) = tileLayer(id, "symbol", "place")
    .put("filter", classIn(*classes))
    .put(
        "layout",
        JSONObject()
            .put("text-field", JSONArray("""["coalesce",["get","name:latin"],["get","name"]]"""))
            .put("text-font", JSONArray().put(font))
            .put("text-size", size),
    ).put(
        "paint",
        JSONObject()
            .put("text-color", colors.label.css())
            .put("text-halo-color", colors.labelHalo.css())
            .put("text-halo-width", 1.5),
    )
