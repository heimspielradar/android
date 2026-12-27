package app.heimspielradar.android.core.domain.location

import app.heimspielradar.android.core.domain.model.GeoPoint
import java.util.Locale

/**
 * Curated list of major German & Baden-Württemberg cities for instant, offline-capable
 * prefix/substring location search.
 */
object LocalCities {

    val cities: List<GeoPoint> = listOf(
        // Baden-Württemberg
        GeoPoint(48.7758, 9.1829, "Stuttgart"),
        GeoPoint(49.0069, 8.4037, "Karlsruhe"),
        GeoPoint(49.4875, 8.4660, "Mannheim"),
        GeoPoint(47.9990, 7.8421, "Freiburg im Breisgau"),
        GeoPoint(48.4011, 9.9876, "Ulm"),
        GeoPoint(49.3988, 8.6724, "Heidelberg"),
        GeoPoint(49.1427, 9.2109, "Heilbronn"),
        GeoPoint(48.5216, 9.0576, "Tübingen"),
        GeoPoint(48.4914, 9.2043, "Reutlingen"),
        GeoPoint(48.7396, 9.3071, "Esslingen am Neckar"),
        GeoPoint(48.8973, 9.1916, "Ludwigsburg"),
        GeoPoint(48.6856, 9.0153, "Böblingen"),
        GeoPoint(48.7073, 9.0029, "Sindelfingen"),
        GeoPoint(48.8922, 8.6946, "Pforzheim"),
        GeoPoint(47.6779, 9.1732, "Konstanz"),
        GeoPoint(48.7037, 9.6528, "Göppingen"),
        GeoPoint(48.8303, 9.3168, "Waiblingen"),
        GeoPoint(48.4735, 7.9448, "Offenburg"),
        GeoPoint(47.6542, 9.4793, "Friedrichshafen"),
        GeoPoint(47.7811, 9.6125, "Ravensburg"),
        GeoPoint(48.7995, 9.7972, "Schwäbisch Gmünd"),
        GeoPoint(48.8378, 10.0933, "Aalen"),
        GeoPoint(48.7606, 8.2398, "Baden-Baden"),
        GeoPoint(47.6156, 7.6615, "Lörrach"),
        GeoPoint(48.0604, 8.4936, "Villingen-Schwenningen"),
        // Major German cities
        GeoPoint(48.1351, 11.5820, "München"),
        GeoPoint(52.5200, 13.4050, "Berlin"),
        GeoPoint(53.5511, 9.9937, "Hamburg"),
        GeoPoint(50.9375, 6.9603, "Köln"),
        GeoPoint(50.1109, 8.6821, "Frankfurt am Main"),
        GeoPoint(48.3705, 10.8978, "Augsburg"),
        GeoPoint(49.4521, 11.0767, "Nürnberg"),
        GeoPoint(49.7913, 9.9534, "Würzburg"),
        GeoPoint(49.8988, 10.9028, "Bamberg"),
        GeoPoint(50.7374, 7.0982, "Bonn"),
        GeoPoint(51.2277, 6.7735, "Düsseldorf"),
        GeoPoint(51.5136, 7.4653, "Dortmund"),
        GeoPoint(51.4556, 7.0116, "Essen"),
        GeoPoint(51.3397, 12.3731, "Leipzig"),
        GeoPoint(51.0504, 13.7373, "Dresden"),
        GeoPoint(52.3759, 9.7320, "Hannover"),
        GeoPoint(53.0793, 8.8017, "Bremen"),
        GeoPoint(51.9607, 7.6261, "Münster"),
        GeoPoint(49.9929, 8.2473, "Mainz"),
        GeoPoint(50.0782, 8.2398, "Wiesbaden"),
        GeoPoint(49.0134, 12.1016, "Regensburg"),
        GeoPoint(49.9456, 11.5713, "Bayreuth"),
    )

    private val indexedCities: List<IndexedCity> = cities.map { city ->
        val lower = city.label.lowercase(Locale.GERMAN)
        IndexedCity(
            point = city,
            lower = lower,
            folded = foldUmlauts(lower),
        )
    }

    fun search(query: String, limit: Int = 6): List<GeoPoint> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        val qLower = trimmed.lowercase(Locale.GERMAN)
        val qFolded = foldUmlauts(qLower)

        val prefixMatches = mutableListOf<GeoPoint>()
        val substringMatches = mutableListOf<GeoPoint>()

        for (entry in indexedCities) {
            when {
                entry.lower.startsWith(qLower) || entry.folded.startsWith(qFolded) -> {
                    prefixMatches.add(entry.point)
                }
                entry.lower.contains(qLower) || entry.folded.contains(qFolded) -> {
                    substringMatches.add(entry.point)
                }
            }
        }

        return (prefixMatches + substringMatches).take(limit)
    }

    private fun foldUmlauts(value: String): String = value
        .replace("ä", "ae")
        .replace("ö", "oe")
        .replace("ü", "ue")
        .replace("ß", "ss")

    private data class IndexedCity(
        val point: GeoPoint,
        val lower: String,
        val folded: String,
    )
}
