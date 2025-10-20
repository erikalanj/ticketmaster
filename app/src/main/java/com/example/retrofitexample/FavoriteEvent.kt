package com.example.retrofitexample.room

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_events")
data class FavoriteEvent(
    @PrimaryKey val eventId: String,
    val name: String?,
    val imageUrl: String?,
    val locationName: String?,
    val addressLine1: String?,
    val city: String?,
    val state: String?,
    val dateTime: String?,
    val priceMin: Double?,
    val priceMax: Double?,
    val priceCurrency: String?,
    val eventUrl: String?
)