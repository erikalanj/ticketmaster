package com.example.retrofitexample

import android.os.Bundle
import android.util.Log
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.retrofitexample.room.FavoriteRoomDatabase
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class FavoritesActivity : AppCompatActivity() {

    private lateinit var favoritesRecyclerView: RecyclerView
    private lateinit var favoritesAdapter: EventsAdapter
    private val favoriteEventsList: MutableList<Event> = mutableListOf()
    private val database by lazy { FavoriteRoomDatabase.getDatabase(this) }
    private val favoriteDao by lazy { database.favoriteEventDao() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_favorites)

        favoritesRecyclerView = findViewById(R.id.recycler_view)
        favoritesRecyclerView.layoutManager = LinearLayoutManager(this)
        favoritesAdapter = EventsAdapter(favoriteEventsList, this)
        favoritesRecyclerView.adapter = favoritesAdapter

        val returnToSearchButton: Button = findViewById(R.id.return_to_search_button)
        returnToSearchButton.setOnClickListener {
            finish()
        }

        observeFavoriteEvents()
    }

    private fun observeFavoriteEvents() { // Fetch events from DB and assign them to variables usable by adapter
        lifecycleScope.launch {
            favoriteDao.getAllFavoriteEvents().collectLatest { favoriteEvents ->
                favoriteEventsList.clear()
                favoriteEvents.forEach { favEvent ->
                    val event = Event(
                        eventId = favEvent.eventId,
                        name = favEvent.name ?: "No Name",
                        url = favEvent.eventUrl ?: "",
                        images = if (favEvent.imageUrl != null) listOf(EventImage(favEvent.imageUrl, 0, 0)) else emptyList(),
                        dates = Dates(StartDateTime(favEvent.dateTime?.substringBefore(" @ ") ?: "", favEvent.dateTime?.substringAfter(" @ ")?.takeIf { it != "TBA" })),
                        priceRanges = if (favEvent.priceMin != null && favEvent.priceMax != null) listOf(PriceRange(favEvent.priceMin, favEvent.priceMax, favEvent.priceCurrency)) else null,
                        _embedded = VenueEmbedded(listOf(Venue(favEvent.locationName ?: "Unknown", City(favEvent.city ?: "Unknown"), State(favEvent.state ?: "Unknown"), Address(favEvent.addressLine1))))
                    )
                    favoriteEventsList.add(event)
                }
                favoritesAdapter.notifyDataSetChanged()

                if (favoriteEventsList.isEmpty() && isFinishing.not()) {
                    finish() // Optionally finish if the list becomes empty
                }


            }
        }
    }
}