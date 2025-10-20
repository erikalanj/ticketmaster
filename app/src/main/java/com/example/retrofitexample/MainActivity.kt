package com.example.retrofitexample

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.retrofitexample.room.FavoriteEventDao
import com.example.retrofitexample.room.FavoriteRoomDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import kotlin.math.sqrt

private const val TAG = "MainActivity"
private const val BASE_URL = "https://app.ticketmaster.com/discovery/v2/"
private const val API_KEY = ""

class MainActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var recyclerView: RecyclerView
    private lateinit var eventAdapter: EventsAdapter
    private lateinit var spinner: Spinner
    private lateinit var cityEditText: EditText
    private lateinit var searchButton: Button
    private var eventList: MutableList<Event> =
        mutableListOf()
    private lateinit var favoriteDao: FavoriteEventDao
    private lateinit var sensorManager: SensorManager
    private var accelerometerSensor: Sensor? = null
    private var lastFavoriteTime: Long = 0
    private var lastFavoritedEventId: String? = null
    private val shakeThreshold = 5f // Value to determine how much device needs to be shaked
    private val shakeDirectionThreshold = -2f // Detect shake to the left (negative X acceleration)
    private val unfavoriteDelayMillis: Long = 5000 // 5 second delay

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        recyclerView = findViewById(R.id.recycler_view)
        spinner = findViewById(R.id.category_spinner)
        cityEditText = findViewById(R.id.city_editText)
        searchButton = findViewById(R.id.search_button)

        val categories =
            listOf("Select Category", "Music", "Sports", "Comedy", "Dance", "Theater", "Family")
        val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, categories)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = spinnerAdapter

        val database = FavoriteRoomDatabase.getDatabase(this)
        favoriteDao = database.favoriteEventDao()

        eventAdapter = EventsAdapter(
            eventList,
            this,
            object :
                OnFavoriteChangeListener {
                override fun onFavoriteChanged(eventId: String, isFavorite: Boolean) {
                    if (isFavorite) {
                        lastFavoriteTime = System.currentTimeMillis()
                        lastFavoritedEventId = eventId
                    } else if (lastFavoritedEventId == eventId) {
                        // Reset if unfavorited through the list itself, not by shake
                        lastFavoriteTime = 0
                        lastFavoritedEventId = null
                    }
                }
            })
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = eventAdapter

        searchButton.setOnClickListener {
            val selectedCategory = spinner.selectedItem.toString()
            val city = cityEditText.text.toString().trim()

            if (selectedCategory == "Select Category") {
                showInputErrorDialog(
                    title = "Event category missing",
                    message = "Event category cannot be empty. Please select an event category."
                )
                return@setOnClickListener
            }

            if (city.isEmpty()) {
                showInputErrorDialog(
                    title = "Location missing",
                    message = "City cannot be empty. Please enter a city."
                )
                return@setOnClickListener
            }
            searchEvents(selectedCategory, city)
        }

        val viewFavoritesButton: Button = findViewById(R.id.view_favorites_button)
        viewFavoritesButton.setOnClickListener {
            lifecycleScope.launch {
                val favoriteEventsFromDb = withContext(Dispatchers.IO) {
                    favoriteDao.getAllFavoriteEvents().firstOrNull() ?: emptyList()
                }
                if (favoriteEventsFromDb.isEmpty()) {
                    showInputErrorDialog(
                        title = "No Favorite Events",
                        message = "Your list of favorite events is currently empty."
                    )
                } else {
                    val favoriteIds = favoriteEventsFromDb.map { it.eventId }
                    val intent = Intent(this@MainActivity, FavoritesActivity::class.java)
                    intent.putStringArrayListExtra("favorite_event_ids", ArrayList(favoriteIds))
                    startActivity(intent)
                }
            }
        }

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometerSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (accelerometerSensor == null) {
            Toast.makeText(this, "Accelerometer sensor not available.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() { // Sensor starts listening when Activity is on main UI
        super.onResume()
        lifecycleScope.launch {
            val favorites = withContext(Dispatchers.IO) {
                favoriteDao.getAllFavoriteEvents().firstOrNull()?.map { it.eventId } ?: emptyList()
            }
            if (::eventAdapter.isInitialized) {
                eventAdapter.updateFavoriteIds(favorites)
            }
        }
        accelerometerSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    override fun onPause() { // Sensor stops listening when Activity is off of main UI
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Left empty just to satisfy interface, but not used
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_ACCELEROMETER) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]

            val acceleration = sqrt(x * x + y * y + z * z)
            val currentTime = System.currentTimeMillis()


            if (lastFavoritedEventId != null &&
                currentTime - lastFavoriteTime < unfavoriteDelayMillis &&
                acceleration > shakeThreshold &&
                x < shakeDirectionThreshold
            ) {
                lastFavoritedEventId?.let { eventIdToUnfavorite ->
                    unfavoriteByShake(eventIdToUnfavorite)
                    // Reset immediately to prevent multiple unfavorites from one shake
                    lastFavoritedEventId = null
                    lastFavoriteTime = 0
                }
            }
        }
    }

    private fun searchEvents(selectedCategory: String, city: String) {
        eventList.clear()
        if (::eventAdapter.isInitialized) {
            eventAdapter.notifyDataSetChanged()
        }

        val retrofit = Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        val service = retrofit.create(TicketMasterService::class.java)
        service.searchEvents(API_KEY, selectedCategory, city)
            .enqueue(object : Callback<EventResponse> { // Most of below is just error handling for actually fetching TicketMaster response
                override fun onResponse(
                    call: Call<EventResponse>,
                    response: Response<EventResponse>
                ) {
                    if (response.isSuccessful) {
                        val events = response.body()?.embedded?.events
                        if (events != null && events.isNotEmpty()) {
                            eventList.addAll(events)
                            if (::eventAdapter.isInitialized) {
                                eventAdapter.notifyDataSetChanged()
                            }
                        } else {
                            showInputErrorDialog(
                                title = "No results",
                                message = "No events found for $selectedCategory in $city."
                            )
                        }
                    } else {
                        showInputErrorDialog(
                            title = "API Error",
                            message = "Failed to fetch data. Code: ${response.code()}, Message: ${response.message()}"
                        )
                        Log.e(TAG, "Response error: ${response.errorBody()?.string()}")
                    }
                }

                override fun onFailure(call: Call<EventResponse>, t: Throwable) {
                    showInputErrorDialog(
                        title = "Network Error",
                        message = "Network error occurred: ${t.localizedMessage}"
                    )
                    Log.e(TAG, "onFailure: ", t)
                }
            })
    }

    private fun showInputErrorDialog(title: String, message: String) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setIcon(android.R.drawable.ic_dialog_alert)
            .setPositiveButton("OKAY") { dialog, _ -> dialog.dismiss() }
            .create()
            .show()
    }

    private fun unfavoriteByShake(eventIdToUnfavorite: String) {
        lifecycleScope.launch { // Coroutine launched on Dispatchers.Main by default
            val existingFavorite = withContext(Dispatchers.IO) {
                favoriteDao.getFavoriteEvent(eventIdToUnfavorite)
            }
            existingFavorite?.let { favoriteEvent ->
                // Perform DB deletion on IO thread
                withContext(Dispatchers.IO) {
                    favoriteDao.delete(favoriteEvent)
                }

                // UI updates and related logic on Main thread
                Toast.makeText(
                    this@MainActivity,
                    "${favoriteEvent.name} unfavorited by shake", // Ensure FavoriteEvent has 'name'
                    Toast.LENGTH_SHORT
                ).show()

                if (::eventAdapter.isInitialized) {
                    val eventPosition = eventList.indexOfFirst { it.eventId == eventIdToUnfavorite }

                    if (eventPosition != -1) {
                        // Notify the adapter about the specific item change
                        eventAdapter.notifyItemChanged(eventPosition, "PAYLOAD_FAVORITE_STATUS_CHANGED")
                    } else {
                        // If not found in current list (list reloaded or something) then refresh
                        eventAdapter.notifyDataSetChanged()
                    }

                    // Updatre favorite id's from database
                    val latestFavoriteIds = withContext(Dispatchers.IO) {
                        favoriteDao.getAllFavoriteEvents().firstOrNull()?.map { it.eventId } ?: emptyList()
                    }
                    eventAdapter.updateFavoriteIds(latestFavoriteIds)
                }
            }
        }
    }
}