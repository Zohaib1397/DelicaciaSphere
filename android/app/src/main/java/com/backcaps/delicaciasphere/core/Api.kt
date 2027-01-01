package com.backcaps.delicaciasphere.core

import com.backcaps.delicaciasphere.BuildConfig
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

class ApiException(val status: Int, message: String, val errors: Map<String, List<String>> = emptyMap()) :
    Exception(errors.values.flatten().joinToString("\n").ifEmpty { message }) {
    val isDifferentShop get() = "different_shop" in errors
    /** The server does not have this endpoint yet. */
    val isMissing get() = status == 404 || status == 405
}

/** Talks to the API. Holds what every request carries: who is asking and where to deliver. */
class Api(private val baseUrl: String = BuildConfig.API_URL) {
    @Volatile var token: String? = null
    @Volatile var guestToken: String? = null
    @Volatile var place: DeliveryPlace? = null
    /** Called when a signed-in request is answered with 401. */
    var onSignedOut: () -> Unit = {}

    /** Answers in place of the server, for tests that draw the screens. */
    var demo: ((method: String, path: String) -> String)? = null

    val http: OkHttpClient = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).build()

    @OptIn(ExperimentalSerializationApi::class)
    val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false; namingStrategy = JsonNamingStrategy.SnakeCase }

    suspend inline fun <reified T> get(path: String, query: Map<String, String> = emptyMap()): T = read(send("GET", path, query))
    suspend inline fun <reified T> post(path: String, body: Map<String, Any?> = emptyMap()): T = read(send("POST", path, body = body))
    suspend inline fun <reified T> put(path: String, body: Map<String, Any?> = emptyMap()): T = read(send("PUT", path, body = body))
    suspend inline fun <reified T> delete(path: String): T = read(send("DELETE", path))
    /** Sends a picture as a form. */
    suspend inline fun <reified T> upload(path: String, field: String, jpeg: ByteArray): T = read(send("POST", path, pictures = mapOf(field to jpeg)))
    /** Saves something that can carry pictures. Without one it goes as JSON. */
    suspend inline fun <reified T> save(path: String, body: Map<String, Any?>, pictures: Map<String, ByteArray>): T = read(send("POST", path, body = body, pictures = pictures))
    /** A private file, such as a receipt. It has no public address. */
    suspend fun file(path: String): ByteArray {
        val request = Request.Builder().url(baseUrl + path).apply { token?.let { header("Authorization", "Bearer $it") } }.build()
        try {
            val response = http.newCall(request).await()
            return withContext(Dispatchers.IO) { response.use { if (it.isSuccessful) it.body?.bytes() else null } } ?: throw ApiException(response.code, "This file could not be opened.")
        } catch (e: IOException) { throw ApiException(0, "No connection. Check your internet and try again.").apply { initCause(e) } }
    }
    /** For answers without content (204) or that nobody reads. */
    suspend fun call(method: String, path: String, body: Map<String, Any?> = emptyMap()) { send(method, path, body = body) }

    inline fun <reified T> read(text: String): T = try { json.decodeFromString<T>(text) } catch (e: SerializationException) {
        throw ApiException(0, "The app could not read the answer. Please update the app or try again.").apply { initCause(e) }
    }

    @Serializable private data class Problem(val message: String? = null, val errors: Map<String, List<String>> = emptyMap())

    suspend fun send(method: String, path: String, query: Map<String, String> = emptyMap(), body: Map<String, Any?> = emptyMap(), pictures: Map<String, ByteArray> = emptyMap()): String {
        demo?.let { return it(method, path) }
        val url = (baseUrl + path).toHttpUrl().newBuilder().apply { query.forEach { (k, v) -> addQueryParameter(k, v) } }.build()
        val sentToken = token
        val request = Request.Builder().url(url).header("Accept", "application/json").apply {
            sentToken?.let { header("Authorization", "Bearer $it") }
            guestToken?.let { header("X-Guest-Token", it) }
            place?.let { p ->
                if (p.latitude != null && p.longitude != null) {
                    header("X-Deliver-Latitude", p.latitude.toString())
                    header("X-Deliver-Longitude", p.longitude.toString())
                }
            }
            val content = if (pictures.isNotEmpty()) MultipartBody.Builder().setType(MultipartBody.FORM).apply {
                    body.toFields().forEach { (name, value) -> addFormDataPart(name, value) }
                    pictures.forEach { (name, file) -> val (ending, type) = when { file.isPdf -> "pdf" to "application/pdf"; file.isPng -> "png" to "image/png"; else -> "jpg" to "image/jpeg" }; addFormDataPart(name, "$name.$ending", file.toRequestBody(type.toMediaType())) }
                }.build()
                else if (body.isEmpty()) null else body.toJson().toString().toRequestBody("application/json".toMediaType())
            method(method, content ?: if (method == "POST" || method == "PUT") ByteArray(0).toRequestBody() else null)
        }.build()

        val (status, text) = try {
            val response = http.newCall(request).await()
            withContext(Dispatchers.IO) { response.use { it.code to it.body?.string().orEmpty() } }
        } catch (e: IOException) { throw ApiException(0, "No connection. Check your internet and try again.").apply { initCause(e) } }
        if (status in 200..299) return text
        val problem = runCatching { Json { ignoreUnknownKeys = true }.decodeFromString<Problem>(text) }.getOrNull()
        if (status == 401 && sentToken != null && sentToken == token) onSignedOut()
        throw ApiException(status, problem?.message ?: "Something went wrong. Please try again.", problem?.errors.orEmpty())
    }
}

val ByteArray.isPng get() = size > 4 && this[0] == 0x89.toByte() && String(this, 1, 3, Charsets.US_ASCII) == "PNG"
val ByteArray.isPdf get() = size > 4 && String(this, 0, 4, Charsets.US_ASCII) == "%PDF"

/** The fields of a form as PHP reads them: `sizes[0][id]`, 1 and 0 for yes and no, and empty for nothing. */
fun Map<String, Any?>.toFields(): List<Pair<String, String>> {
    fun fields(name: String, value: Any?): List<Pair<String, String>> = when (value) {
        null -> listOf(name to "")
        is Boolean -> listOf(name to if (value) "1" else "0")
        is Map<*, *> -> value.flatMap { (key, one) -> fields("$name[$key]", one) }
        is List<*> -> value.flatMapIndexed { i, one -> fields("$name[$i]", one) }
        else -> listOf(name to value.toString())
    }
    return flatMap { (name, value) -> fields(name, value) }
}

fun Any?.toJson(): JsonElement = when (this) {
    null -> JsonNull
    is JsonElement -> this
    is Boolean -> JsonPrimitive(this)
    is Number -> JsonPrimitive(this)
    is Map<*, *> -> JsonObject(entries.associate { it.key.toString() to it.value.toJson() })
    is Iterable<*> -> JsonArray(map { it.toJson() })
    else -> JsonPrimitive(toString())
}

private suspend fun Call.await(): Response = suspendCancellableCoroutine { c ->
    c.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) { if (c.isActive) c.resumeWithException(e) }
        override fun onResponse(call: Call, response: Response) { if (c.isActive) c.resume(response) else response.close() }
    })
}
