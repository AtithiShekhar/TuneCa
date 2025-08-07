package com.audioplayer.tunecamusicdownloader

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import retrofit2.Response

data class IpLocationResponse(
    val ip: String,
    val location: String
)

interface IpLocationApi {
    @GET("json/")
    suspend fun getIpLocation(): Response<IpApiResponse>
}

data class IpApiResponse(
    val query: String,
    val city: String,
    val country: String,
    val status: String
)

data class IpLocationInfo(
    val ip: String,
    val location: String
)
class LocationService {
    suspend fun getDeviceIpAndLocation(): Result<IpLocationInfo> {
        return try {
            val retrofit = Retrofit.Builder()
                .baseUrl("http://ip-api.com/")
                .addConverterFactory(GsonConverterFactory.create())
                .build()

            val api = retrofit.create(IpLocationApi::class.java)
            val response = api.getIpLocation()

            if (response.isSuccessful && response.body() != null) {
                val data = response.body()!!
                Result.success(IpLocationInfo(data.query, "${data.city}, ${data.country}"))
            } else {
                Result.failure(Exception("Failed to get location"))
            }
        } catch (e: Exception) {
            Result.failure(e) } } }


