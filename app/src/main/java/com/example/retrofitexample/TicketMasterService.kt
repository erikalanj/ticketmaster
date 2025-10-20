package com.example.retrofitexample

import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Query

interface TicketMasterService {
    @GET("events.json")
    fun searchEvents(
        @Query("apikey") apiKey: String,
        @Query("keyword") keyword: String,
        @Query("city") city: String,
        @Query("sort") sort: String = "date,asc"
    ): Call<EventResponse>
}

