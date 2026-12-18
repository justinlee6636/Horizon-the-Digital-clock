package com.example.data

import com.example.model.LocationInfo
import com.example.model.SavedStayPlace
import com.example.model.StayPlaceCategory
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class StayClassificationResult(
    val category: StayPlaceCategory,
    val shouldTrack: Boolean,
    val placeLabel: String,
    val detailText: String,
    val matchedSavedPlace: SavedStayPlace? = null
)

object StayPlaceClassifier {

    private val excludedPublicKeywords = listOf(
        "diner", "restaurant", "bistro", "eatery", "cafe", "coffee", "bakery",
        "mall", "shopping center", "shopping centre", "plaza", "outlet", "supermarket",
        "grocery", "store", "shop", "market", "fast food", "burger", "pizza",
        "bar ", "pub", "tavern", "club", "cinema", "theater", "theatre",
        "gym", "fitness", "stadium", "arena", "gas station", "petrol", "fuel",
        "airport", "terminal", "train station", "bus station", "subway", "metro",
        "hospital", "clinic", "pharmacy", "bank", "office building", "factory",
        "warehouse", "park", "zoo", "museum", "school", "university", "campus"
    )

    private val hotelKeywords = listOf(
        "hotel", "inn", "resort", "motel", "lodge", "hostel", "suites", "suite",
        "guesthouse", "guest house", "bed & breakfast", "b&b", "hilton", "marriott",
        "hyatt", "sheraton", "holiday inn", "accor", "ibis", "westin", "novotel",
        "radisson", "wyndham", "meridian", "shangri-la", "mandarin oriental", "airbnb"
    )

    private val residenceKeywords = listOf(
        "home", "residence", "residential", "apartment", "apt", "condo", "condominium",
        "villa", "house", "townhouse", "flat", "manor", "estate", "cottages", "cottage",
        "quarters", "dorm", "dormitory", "homestay", "court", "terrace", "gardens",
        "lane", "drive", "way", "avenue", "street", "rd", "st"
    )

    fun classifyPlace(
        location: LocationInfo?,
        savedPlaces: List<SavedStayPlace>,
        residencesOnlyEnabled: Boolean
    ): StayClassificationResult {
        if (location == null || (location.latitude == 0.0 && location.longitude == 0.0)) {
            return StayClassificationResult(
                category = StayPlaceCategory.UNKNOWN,
                shouldTrack = false,
                placeLabel = "Waiting for location",
                detailText = "Grant location permission to track Home, Residences & Hotels"
            )
        }

        val nearestSaved = savedPlaces
            .map { place -> place to distanceMeters(location.latitude, location.longitude, place.latitude, place.longitude) }
            .filter { (_, dist) -> dist <= 350.0 }
            .minByOrNull { (_, dist) -> dist }
            ?.first

        if (nearestSaved != null) {
            return StayClassificationResult(
                category = nearestSaved.category,
                shouldTrack = true,
                placeLabel = "${nearestSaved.name} (${nearestSaved.category.displayName})",
                detailText = "Saved ${nearestSaved.category.displayName.lowercase()} • Stay tracked",
                matchedSavedPlace = nearestSaved
            )
        }

        val hint = listOf(location.placeHint, location.cityName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val lower = hint.lowercase()

        if (excludedPublicKeywords.any { kw -> lower.contains(kw) }) {
            val shown = location.placeHint.ifBlank { location.displayLocation }
            return StayClassificationResult(
                category = StayPlaceCategory.PUBLIC_EXCLUDED,
                shouldTrack = false,
                placeLabel = shown,
                detailText = if (residencesOnlyEnabled) {
                    "Not tracked — commercial / diner / mall stop ignored"
                } else {
                    "Commercial venue detected"
                }
            )
        }

        if (hotelKeywords.any { kw -> lower.contains(kw) }) {
            val shown = location.placeHint.ifBlank { location.displayLocation }
            return StayClassificationResult(
                category = StayPlaceCategory.HOTEL,
                shouldTrack = true,
                placeLabel = shown,
                detailText = "Hotel stay detected & tracked"
            )
        }

        if (residenceKeywords.any { kw -> lower.contains(kw) }) {
            val shown = location.placeHint.ifBlank { location.displayLocation }
            return StayClassificationResult(
                category = StayPlaceCategory.RESIDENCE,
                shouldTrack = true,
                placeLabel = shown,
                detailText = "Residence area detected & tracked"
            )
        }

        val shown = location.placeHint.ifBlank { location.displayLocation }
        return if (!residencesOnlyEnabled) {
            StayClassificationResult(
                category = StayPlaceCategory.UNKNOWN,
                shouldTrack = true,
                placeLabel = shown,
                detailText = "Location tracking unrestricted"
            )
        } else {
            StayClassificationResult(
                category = StayPlaceCategory.UNKNOWN,
                shouldTrack = false,
                placeLabel = shown,
                detailText = "Not saved as Home / Residence / Hotel yet"
            )
        }
    }

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }
}
