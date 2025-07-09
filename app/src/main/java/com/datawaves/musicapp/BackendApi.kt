package com.datawaves.musicapp

import com.google.android.gms.tasks.Task
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseReference
import kotlinx.coroutines.suspendCancellableCoroutine
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import retrofit2.Response
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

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

suspend fun DatabaseReference.await(): DataSnapshot {
    return suspendCancellableCoroutine { continuation ->
        get().addOnSuccessListener { snapshot ->
            continuation.resume(snapshot)
        }.addOnFailureListener { exception ->
            continuation.resumeWithException(exception) } } }

suspend fun <T> Task<T>.await(): T {
    return suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { result ->
            continuation.resume(result)
        }.addOnFailureListener { exception ->
            continuation.resumeWithException(exception) } } }