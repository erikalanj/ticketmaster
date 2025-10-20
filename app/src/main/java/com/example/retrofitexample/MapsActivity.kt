package com.example.retrofitexample

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.location.Geocoder
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.retrofitexample.room.FavoriteRoomDatabase
import com.example.retrofitexample.room.FavoriteEvent
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

class MapsActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var mMap: GoogleMap
    private var eventAddress: String = ""
    private var eventName: String = ""
    private var eventId: String? = null
    private var eventImageUrl: String? = null
    private var eventLocationName: String? = null
    private var eventAddressLine1: String? = null
    private var eventCity: String? = null
    private var eventState: String? = null
    private var eventDateTime: String? = null
    private var eventPriceMin: Double? = null
    private var eventPriceMax: Double? = null
    private var eventPriceCurrency: String? = null
    private var eventUrl: String? = null
    private lateinit var addToFavoritesButton: Button
    private val database by lazy { FavoriteRoomDatabase.getDatabase(this) }
    private val favoriteDao by lazy { database.favoriteEventDao() }
    private val activityScope = CoroutineScope(Dispatchers.IO)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_maps)

        val intent = getIntent()
        eventAddress = intent.getStringExtra("event_address") ?: ""
        eventName = intent.getStringExtra("event_name") ?: "Event Location"
        eventId = intent.getStringExtra("event_id")
        eventImageUrl = intent.getStringExtra("event_image_url")
        eventLocationName = intent.getStringExtra("event_location_name")
        eventAddressLine1 = intent.getStringExtra("event_address_line1")
        eventCity = intent.getStringExtra("event_city")
        eventState = intent.getStringExtra("event_state")
        eventDateTime = intent.getStringExtra("event_date_time")
        eventPriceMin = if (intent.hasExtra("event_price_min")) intent.getDoubleExtra("event_price_min", Double.NaN).takeIf { !it.isNaN() } else null
        eventPriceMax = if (intent.hasExtra("event_price_max")) intent.getDoubleExtra("event_price_max", Double.NaN).takeIf { !it.isNaN() } else null
        eventPriceCurrency = intent.getStringExtra("event_price_currency")
        eventUrl = intent.getStringExtra("event_url")

        addToFavoritesButton = findViewById(R.id.add_to_favorites_button)
        addToFavoritesButton.setOnClickListener {
            addToFavorites()
        }

        // Check the initial favorite status when the activity is created
        eventId?.let { checkFavoriteStatus(it) }

        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        val returnToSearchButton: Button = findViewById(R.id.return_to_search_button_maps)
        returnToSearchButton.setOnClickListener {
            finish()
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap

        if (eventAddress.isNotEmpty()) {
            val latLng = getLatLngFromAddress(eventAddress)
            if (latLng != null) {
                val markerOptions = MarkerOptions().position(latLng).title(eventName)
                mMap.addMarker(markerOptions)
                mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f))
            } else {
                Toast.makeText(this, "Could not find location for this address", Toast.LENGTH_SHORT).show()
                // Optionally, you could finish() the activity here if you can't show the location
            }
        } else {
            Toast.makeText(this, "Address information is missing", Toast.LENGTH_SHORT).show()
            // Optionally, you could finish() the activity here if you can't show the location
        }
    }

    private fun getLatLngFromAddress(address: String): LatLng? {
        val geocoder = Geocoder(this)
        return try {
            val addressList = geocoder.getFromLocationName(address, 1)
            if (addressList != null && addressList.isNotEmpty()) {
                val location = addressList[0]
                LatLng(location.latitude, location.longitude)
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting LatLng from address: ${e.message}")
            null
        }
    }

    private fun addToFavorites() {
        eventId?.let { id ->
            activityScope.launch(Dispatchers.IO) {
                val existingFavorite = favoriteDao.getFavoriteEvent(id)
                if (existingFavorite == null) {
                    val favorite = FavoriteEvent(
                        eventId = id,
                        name = eventName,
                        imageUrl = eventImageUrl,
                        locationName = eventLocationName,
                        addressLine1 = eventAddressLine1,
                        city = eventCity,
                        state = eventState,
                        dateTime = eventDateTime,
                        priceMin = eventPriceMin,
                        priceMax = eventPriceMax,
                        priceCurrency = eventPriceCurrency,
                        eventUrl = eventUrl
                    )
                    favoriteDao.insert(favorite)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@MapsActivity, "$eventName added to favorites", Toast.LENGTH_SHORT).show()
                        updateFavoriteIcon(addToFavoritesButton, true) // Update UI
                    }
                } else {
                    favoriteDao.delete(existingFavorite)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@MapsActivity, "$eventName removed from favorites", Toast.LENGTH_SHORT).show()
                        updateFavoriteIcon(addToFavoritesButton, false) // Update UI
                    }
                }
            }
        } ?: run {
            Toast.makeText(this@MapsActivity, "Event ID is missing, cannot add to favorites", Toast.LENGTH_SHORT).show()
        }
    }

    private fun checkFavoriteStatus(eventId: String) {
        activityScope.launch(Dispatchers.IO) {
            val isFavorite = favoriteDao.getFavoriteEvent(eventId) != null
            withContext(Dispatchers.Main) {
                updateFavoriteIcon(addToFavoritesButton, isFavorite)
            }
        }
    }

    private fun updateFavoriteIcon(button: Button, isFavorite: Boolean) {
        val customGreenHex = "#4CAF50" // Using static colors for consistency
        val customRedHex = "#F44336"
        if (isFavorite) {
            button.text = "Unfavorite Event"
            button.setBackgroundColor(Color.parseColor(customRedHex))
            button.tag = true
        } else {
            button.text = "Favorite Event"
            button.setBackgroundColor(Color.parseColor(customGreenHex))
            button.tag = false
        }
    }

    companion object {
        private const val TAG = "MapsActivity"
    }
}