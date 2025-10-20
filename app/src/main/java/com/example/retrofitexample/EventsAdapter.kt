package com.example.retrofitexample

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.text.format.DateUtils.formatDateTime
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.retrofitexample.room.FavoriteEvent
import com.example.retrofitexample.room.FavoriteRoomDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

interface OnFavoriteChangeListener {
    fun onFavoriteChanged(eventId: String, isFavorite: Boolean)
}

class EventsAdapter(
    private val events: List<Event>,
    private val context: Context,
    private val favoriteChangeListener: OnFavoriteChangeListener? = null,
    private var favoriteIds: Set<String> = emptySet()
) : RecyclerView.Adapter<EventsAdapter.EventViewHolder>() {

    private val database by lazy { FavoriteRoomDatabase.getDatabase(context) } // Sort of like lateinit, but a bit better
    private val favoriteDao by lazy { database.favoriteEventDao() }

    inner class EventViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val eventName: TextView = itemView.findViewById(R.id.event_title_textView)
        val location: TextView = itemView.findViewById(R.id.location_textView)
        val address: TextView = itemView.findViewById(R.id.address_textView)
        val dateTime: TextView = itemView.findViewById(R.id.date_textView)
        val priceRange: TextView = itemView.findViewById(R.id.price_range_textView)
        val eventImage: ImageView = itemView.findViewById(R.id.event_image)
        val seeTicketsButton: Button = itemView.findViewById(R.id.see_tickets_button)
        val favoriteButton: Button = itemView.findViewById(R.id.favorite_button)
        val showLocationButton: Button = itemView.findViewById(R.id.show_location_button)

        init {
            seeTicketsButton.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    val currentItem = events[position]
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        data = Uri.parse(currentItem.url)
                    }
                    itemView.context.startActivity(intent)
                }
            }

            favoriteButton.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    val currentItem = events[position]
                    val isCurrentlyFavorite = favoriteButton.tag == true
                    val bestImage = currentItem.images.maxByOrNull { it.width * it.height }
                    val price = currentItem.priceRanges?.firstOrNull()
                    val venue = currentItem._embedded?.venues?.firstOrNull()

                    val favorite = FavoriteEvent(
                        eventId = currentItem.eventId,
                        name = currentItem.name,
                        imageUrl = bestImage?.url,
                        locationName = "${venue?.name ?: "Unknown Venue"}, ${venue?.city?.name ?: "Unknown City"}",
                        addressLine1 = venue?.address?.line1,
                        city = venue?.city?.name,
                        state = venue?.state?.name,
                        dateTime = formatDateTime( // In retrospect, not the smartest idea to implement this function
                            currentItem.dates.start.localDate,
                            currentItem.dates.start.localTime ?: ""
                        ),
                        priceMin = price?.min,
                        priceMax = price?.max,
                        priceCurrency = price?.currency,
                        eventUrl = currentItem.url
                    )

                    CoroutineScope(Dispatchers.IO).launch {
                        if (isCurrentlyFavorite) {
                            favoriteDao.delete(favorite)
                            Log.d(TAG, "Removed ${currentItem.name} from favorites")
                            withContext(Dispatchers.Main) {
                                updateFavoriteIcon(favoriteButton, false)
                                favoriteChangeListener?.onFavoriteChanged(currentItem.eventId, false)
                            }
                        } else {
                            favoriteDao.insert(favorite)
                            Log.d(TAG, "Added ${currentItem.name} to favorites")
                            withContext(Dispatchers.Main) {
                                updateFavoriteIcon(favoriteButton, true)
                                favoriteChangeListener?.onFavoriteChanged(currentItem.eventId, true)
                            }
                        }
                    }
                }
            }

            showLocationButton.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    val currentItem = events[position]
                    val venue = currentItem._embedded?.venues?.firstOrNull()
                    val address = venue?.address?.line1
                    val city = venue?.city?.name
                    val state = venue?.state?.name

                    if (!address.isNullOrEmpty() && !city.isNullOrEmpty() && !state.isNullOrEmpty()) {
                        val fullAddress = "$address, $city, $state"
                        val intent = Intent(itemView.context, MapsActivity::class.java)
                        intent.putExtra("event_address", fullAddress)
                        intent.putExtra("event_name", currentItem.name)
                        intent.putExtra("event_location_name", venue?.name ?: "Unknown Venue")
                        intent.putExtra("event_address_line1", venue?.address?.line1 ?: "")
                        intent.putExtra("event_city", venue?.city?.name ?: "")
                        intent.putExtra("event_state", venue?.state?.name ?: "")
                        intent.putExtra("event_date_time", formatDateTime(currentItem.dates.start.localDate, currentItem.dates.start.localTime ?: ""))
                        intent.putExtra("event_price_min", currentItem.priceRanges?.firstOrNull()?.min)
                        intent.putExtra("event_price_max", currentItem.priceRanges?.firstOrNull()?.max)
                        intent.putExtra("event_price_currency", currentItem.priceRanges?.firstOrNull()?.currency)
                        intent.putExtra("event_image_url", currentItem.images.maxByOrNull { it.width * it.height }?.url)
                        intent.putExtra("event_url", currentItem.url)
                        intent.putExtra("event_id", currentItem.eventId)

                        itemView.context.startActivity(intent)
                    } else {
                        Toast.makeText(
                            itemView.context,
                            "Location information is not available",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EventViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.user_row, parent, false)
        return EventViewHolder(view)
    }

    override fun onBindViewHolder(holder: EventViewHolder, position: Int) {
        val currentItem = events[position]
        holder.eventName.text = currentItem.name

        val venue = currentItem._embedded?.venues?.firstOrNull()
        holder.location.text = "${venue?.name ?: "Unknown Venue"}, ${venue?.city?.name ?: "Unknown City"}"
        holder.address.text =
            "Address: ${venue?.address?.line1 ?: "Unknown Address"}, ${venue?.city?.name ?: "Unknown City"}, ${venue?.state?.name ?: "Unknown State"}"
        holder.dateTime.text =
            "Date: ${formatDateTime(currentItem.dates.start.localDate, currentItem.dates.start.localTime ?: "")}"
        holder.priceRange.text = currentItem.priceRanges?.firstOrNull()?.let {
            "Price Range: $%.2f - $%.2f".format(it.min, it.max)
        } ?: ""

        Glide.with(holder.itemView.context)
            .load(currentItem.images.maxByOrNull { it.width * it.height }?.url)
            .placeholder(R.drawable.baseline_accessibility_24)
            .error(R.drawable.baseline_accessibility_24)
            .into(holder.eventImage)

        CoroutineScope(Dispatchers.IO).launch {
            val favoriteEvent = favoriteDao.getFavoriteEvent(currentItem.eventId)
            val isFavorite = favoriteEvent != null
            withContext(Dispatchers.Main) {
                holder.favoriteButton.tag = isFavorite
                updateFavoriteIcon(holder.favoriteButton, isFavorite)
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

    private fun formatDateTime(date: String, time: String): String {
        return try {
            val input = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            val output = SimpleDateFormat("MM/dd/yyyy @ h:mm a", Locale.getDefault())
            output.format(input.parse("$date $time")!!)
        } catch (e: Exception) {
            "$date @ $time"
        }
    }

    override fun getItemCount(): Int {
        return events.size
    }

    companion object {
        private const val TAG = "EventsAdapter"
    }

    fun updateFavoriteIds(updatedIds: List<String>) {
        favoriteIds = updatedIds.toSet()
        notifyDataSetChanged()
    }

}