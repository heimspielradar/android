package app.heimspielradar.android.feature.radar.venue

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import app.heimspielradar.android.core.domain.model.Venue

/**
 * Opens turn-by-turn navigation / map pin for a [Venue] using the system Maps app (`geo:` URI)
 * with a safe browser fallback to Google Maps if no maps app handles the `geo:` intent.
 */
fun openMapsNavigation(context: Context, venue: Venue) {
    val lat = venue.latitude
    val lng = venue.longitude

    val (primaryUri, fallbackUri) = if (lat != null && lng != null && lat.isFinite() && lng.isFinite()) {
        val encodedName = Uri.encode(venue.name.ifBlank { "Spielhalle" })
        val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($encodedName)")
        val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng")
        geoUri to webUri
    } else {
        val addressQuery = buildVenueAddressQuery(venue)
        val encodedQuery = Uri.encode(addressQuery)
        val geoUri = Uri.parse("geo:0,0?q=$encodedQuery")
        val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$encodedQuery")
        geoUri to webUri
    }

    val primaryIntent = Intent(Intent.ACTION_VIEW, primaryUri).apply {
        if (context !is Activity) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    try {
        context.startActivity(primaryIntent)
    } catch (_: ActivityNotFoundException) {
        val fallbackIntent = Intent(Intent.ACTION_VIEW, fallbackUri).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching {
            context.startActivity(fallbackIntent)
        }
    }
}

internal fun buildVenueAddressQuery(venue: Venue): String {
    val cityLine = listOf(venue.postalCode, venue.city)
        .filter { it.isNotBlank() }
        .joinToString(" ")
    return listOf(venue.name, venue.street, cityLine)
        .filter { it.isNotBlank() }
        .joinToString(", ")
        .ifBlank { "Basketballhalle" }
}
