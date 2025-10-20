package com.example.retrofitexample

import com.google.gson.annotations.SerializedName

data class EventResponse(
    @SerializedName("_embedded") val embedded: Embedded
)

data class Embedded(
    val events: List<Event>
)

data class Event(
    @SerializedName("id") val eventId: String, // Added id so that I can more easily add to favorites
    val name: String,
    val url: String,
    val images: List<EventImage>,
    val dates: Dates,
    val priceRanges: List<PriceRange>?, // Made nullable because its not shown sometimes
    @SerializedName("_embedded") val _embedded: VenueEmbedded
)

data class EventImage(
    val url: String,
    val width: Int,
    val height: Int
)

data class Dates(
    val start: StartDateTime
)

data class StartDateTime(
    val localDate: String,
    val localTime: String?
)

data class PriceRange(
    val min: Double?,
    val max: Double?,
    val currency: String?
)

data class VenueEmbedded(
    val venues: List<Venue>
)

data class Venue(
    val name: String,
    val city: City,
    val state: State,
    val address: Address
)

data class City(val name: String)
data class State(val name: String)
data class Address(val line1: String?)
