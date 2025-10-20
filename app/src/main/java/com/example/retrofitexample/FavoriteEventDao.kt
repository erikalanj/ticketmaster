package com.example.retrofitexample.room

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteEventDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(favoriteEvent: FavoriteEvent)

    @Delete
    suspend fun delete(favoriteEvent: FavoriteEvent)

    @Query("SELECT * FROM favorite_events WHERE eventId = :eventId")
    suspend fun getFavoriteEvent(eventId: String): FavoriteEvent?

    @Query("SELECT * FROM favorite_events")
    fun getAllFavoriteEvents(): Flow<List<FavoriteEvent>>
}