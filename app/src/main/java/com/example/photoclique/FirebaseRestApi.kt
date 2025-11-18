package com.example.photoclique

import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GetTokenResult
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// Service for Firebase RD
/*(East, 2023)*/
/**
 * Retrofit interface that maps to Firebase Realtime Database REST endpoints.
 *
 * Paths follow the Firebase convention, ending with `.json`.
 */
interface FirebaseRestService {

    //Albums

    /**
     * Creates or updates an album at /Albums/{albumId}.json.
     */
    @PUT("Albums/{albumId}.json")
    suspend fun putAlbum(
        @Path("albumId") albumId: String,
        @Body album: Album
    )

    /**
     * Gets all albums where ownerUserEmail == the given value.
     * Uses Realtime Database query params: orderBy & equalTo.
     */
    @GET("Albums.json")
    suspend fun listOwnerAlbums(
        @Query("orderBy") orderBy: String = "\"ownerUserEmail\"",
        @Query("equalTo") equalToQuoted: String   // must be JSON-quoted already
    ): Map<String, Album>?

    /**
     * Finds albums where joinCode == the given value.
     */
    @GET("Albums.json")
    suspend fun findByJoinCode(
        @Query("orderBy") orderBy: String = "\"joinCode\"",
        @Query("equalTo") equalToQuoted: String
    ): Map<String, Album>?

    /**
     * Gets a single album by ID.
     */
    @GET("Albums/{albumId}.json")
    suspend fun getAlbum(@Path("albumId") albumId: String): Album?

    //Images

    /**
     * Creates or updates an image under /AlbumImages/{albumId}/{imageId}.json.
     */
    @PUT("AlbumImages/{albumId}/{imageId}.json")
    suspend fun putImage(
        @Path("albumId") albumId: String,
        @Path("imageId") imageId: String,
        @Body image: AlbumImage
    )

    /**
     * Lists all images for a given album.
     */
    @GET("AlbumImages/{albumId}.json")
    suspend fun listImages(@Path("albumId") albumId: String): Map<String, AlbumImage>?

    /**
     * Deletes a single image from an album.
     */
    @DELETE("AlbumImages/{albumId}/{imageId}.json")
    suspend fun deleteImage(
        @Path("albumId") albumId: String,
        @Path("imageId") imageId: String
    )

    //Activity

    /**
     * Logs an album activity event under /AlbumActivity/{albumId}/{eventId}.json.
     */
    @PUT("AlbumActivity/{albumId}/{eventId}.json")
    suspend fun putActivity(
        @Path("albumId") albumId: String,
        @Path("eventId") eventId: String,
        @Body event: AlbumActivityEvent
    )

    /**
     * Lists all activity events for a given album.
     */
    @GET("AlbumActivity/{albumId}.json")
    suspend fun listActivity(
        @Path("albumId") albumId: String
    ): Map<String, AlbumActivityEvent>?

    //Memberships

    /**
     * Adds/updates an album member at /AlbumMembers/{albumId}/{uid}.json.
     */
    @PUT("AlbumMembers/{albumId}/{uid}.json")
    suspend fun putAlbumMember(
        @Path("albumId") albumId: String,
        @Path("uid") uid: String,
        @Body member: AlbumMember
    )

    /**
     * Adds/updates a user membership at /UserMemberships/{uid}/{albumId}.json.
     */
    @PUT("UserMemberships/{uid}/{albumId}.json")
    suspend fun putUserMembership(
        @Path("uid") uid: String,
        @Path("albumId") albumId: String,
        @Body membership: UserMembership
    )

    /**
     * Lists all album memberships for a given user.
     */
    @GET("UserMemberships/{uid}.json")
    suspend fun listMemberships(
        @Path("uid") uid: String
    ): Map<String, UserMembership>?
}


/**
 * Generic suspend extension to await a Google Task<T> using coroutines
 * without adding the `kotlinx-coroutines-play-services` dependency.
 */
private suspend fun <T> Task<T>.awaitResult(): T =
    suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (!cont.isCompleted) cont.resume(result)
        }
        addOnFailureListener { e ->
            if (!cont.isCompleted) cont.resumeWithException(e)
        }
        addOnCanceledListener {
            if (!cont.isCompleted) cont.cancel()
        }
    }

/**
 * OkHttp Interceptor that appends ?auth=<ID_TOKEN> to every request if a user is logged in.
 *
 * This runs on an OkHttp background thread, so `runBlocking` is acceptable here
 * (we only block the interceptor thread, not the main UI thread).
 */
private class AuthQueryParamInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()

        // Get current user's ID token (synchronously via runBlocking)
        val token: String? = runBlocking {
            val user = FirebaseAuth.getInstance().currentUser
            if (user != null) {
                try {
                    val result: GetTokenResult = user.getIdToken(true).awaitResult()
                    result.token
                } catch (_: Exception) {
                    null
                }
            } else {
                null
            }
        }

        // If we have a token, attach it as `auth` query param to the URL
        val newUrl = if (!token.isNullOrBlank()) {
            original.url.newBuilder().addQueryParameter("auth", token).build()
        } else {
            original.url
        }

        val newReq = original.newBuilder().url(newUrl).build()
        return chain.proceed(newReq)
    }
}

/**
 * Singleton that builds and exposes a Retrofit client pointing at
 * your Firebase Realtime Database REST endpoint.
 *
 * By default, baseUrl is set to your project URL.
 * You can override it at startup using [init] if needed.
 */
object FirebaseRestApi {

    // Base URL for Firebase Realtime Database (must end with '/')
    @Volatile
    private var baseUrl: String = "https://photoclique-4ad78-default-rtdb.firebaseio.com/"

    /**
     * Optionally change the database host at runtime.
     * Example: FirebaseRestApi.init("your-project-id-default-rtdb")
     *
     * This resets the cached Retrofit service so it will be rebuilt.
     */
    fun init(databaseName: String) {
        baseUrl = "https://$databaseName.firebaseio.com/"
        // Force rebuild next time service is accessed
        _service = null
    }

    // OkHttp client with an interceptor to add auth query param
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(AuthQueryParamInterceptor())
            .build()
    }

    // Backing field for Retrofit service (lazy + thread-safe)
    @Volatile
    private var _service: FirebaseRestService? = null

    /**
     * Lazily created Retrofit service for making REST calls.
     * Uses double-checked locking to create Retrofit only once.
     */
    val service: FirebaseRestService
        get() {
            var s = _service
            if (s == null) {
                synchronized(this) {
                    s = _service
                    if (s == null) {
                        s = Retrofit.Builder()
                            .baseUrl(baseUrl.ensureSlash())            // Ensure trailing slash
                            .addConverterFactory(GsonConverterFactory.create())
                            .client(client)
                            .build()
                            .create(FirebaseRestService::class.java)
                        _service = s
                    }
                }
            }
            return s!!
        }

    /**
     * Ensures this String ends with '/'.
     * Required by Retrofit baseUrl.
     */
    private fun String.ensureSlash(): String =
        if (endsWith("/")) this else "$this/"
}
//References
//East, 2023. Kotlin and Firebase-Based Toy Project: Implementation of Chat Messenger Function. [Online]
//Available at: https://medium.com/@eastlight.d.90/kotlin-and-firebase-based-toy-project-implementation-of-chat-messenger-function-45712ca0b9ec
//[Accessed 14 November 2025].


