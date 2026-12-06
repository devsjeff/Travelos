// Talks to the Cloudflare Worker in backend/ (D1 for records, R2 for photos).
package com.travelos.india.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

val AppJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

@Serializable private data class UserBody(val user: User)
@Serializable private data class ListingsBody(val listings: List<Listing> = emptyList())
@Serializable private data class BookingsBody(val bookings: List<Booking> = emptyList())
@Serializable private data class LogBody(val entries: List<LogEntry> = emptyList())
@Serializable private data class UrlBody(val url: String)
@Serializable private data class ErrorBody(val error: String = "")
@Serializable private data class ReplyBody(val reply: String = "")
@Serializable private data class LoginBody(val email: String, val password: String)
@Serializable private data class CodeBody(val code: String)
@Serializable private data class PhoneBody(val phone: String)
@Serializable private data class StatusBody(val status: String, val note: String)
@Serializable private data class AiBody(val messages: List<ChatMessage>, val city: String)

class CloudApi(private val baseUrl: String, private val token: () -> String?) : TravelApi {
    override val isDemo = false

    private suspend fun send(method: String, path: String, body: ByteArray? = null, contentType: String = "application/json", timeout: Int = 15_000): String =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 10_000
                    readTimeout = timeout
                    token()?.let { setRequestProperty("Authorization", "Bearer $it") }
                    if (body != null) {
                        doOutput = true
                        setRequestProperty("Content-Type", contentType)
                        setFixedLengthStreamingMode(body.size)
                    }
                }
                body?.let { bytes -> connection.outputStream.use { it.write(bytes) } }
                val status = connection.responseCode
                val stream = if (status < 400) connection.inputStream else connection.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (status >= 400) {
                    val message = runCatching { AppJson.decodeFromString<ErrorBody>(text).error }.getOrNull()
                    throw ApiException(message?.ifBlank { null } ?: "Server error ($status)", status)
                }
                text
            } catch (e: IOException) {
                throw ApiException("Cannot reach the server. Check your internet connection.")
            } finally {
                connection?.disconnect()
            }
        }

    private inline fun <reified T> decode(text: String): T =
        runCatching { AppJson.decodeFromString<T>(text) }.getOrElse { throw ApiException("Unexpected reply from the server") }

    private suspend inline fun <reified R> get(path: String): R = decode(send("GET", path))
    private suspend inline fun <reified B, reified R> post(path: String, body: B, method: String = "POST"): R =
        decode(send(method, path, AppJson.encodeToString(body).toByteArray()))

    override suspend fun catalog(): Catalog = get("/catalog")
    override suspend fun register(request: RegisterRequest): Session = post("/auth/register", request)
    override suspend fun login(email: String, password: String): Session = post("/auth/login", LoginBody(email, password))
    override suspend fun me(): User = get<UserBody>("/me").user
    override suspend fun becomePartner(phone: String): User = post<PhoneBody, UserBody>("/me/partner", PhoneBody(phone)).user
    override suspend fun claimOwner(code: String): User = post<CodeBody, UserBody>("/auth/claim-owner", CodeBody(code)).user
    override suspend fun deleteAccount() { send("DELETE", "/me") }

    override suspend fun myListings(): List<Listing> = get<ListingsBody>("/partner/listings").listings
    override suspend fun saveListing(listing: Listing): Listing =
        if (listing.id.isBlank()) post("/partner/listings", listing) else post("/partner/listings/${listing.id}", listing, "PUT")
    override suspend fun deleteListing(id: String) { send("DELETE", "/partner/listings/$id") }
    override suspend fun uploadPhoto(jpeg: ByteArray): String =
        decode<UrlBody>(send("POST", "/photos", jpeg, "image/jpeg", 40_000)).url

    override suspend fun createBooking(request: BookingRequest): Booking = post("/bookings", request)
    override suspend fun bookings(asRole: String): List<Booking> = get<BookingsBody>("/bookings?as=$asRole").bookings
    override suspend fun setBookingStatus(id: String, status: String, note: String): Booking = post("/bookings/$id/status", StatusBody(status, note), "PUT")

    override suspend fun adminListings(): List<Listing> = get<ListingsBody>("/admin/listings").listings
    override suspend fun reviewListing(id: String, status: String, note: String) {
        post<StatusBody, Listing>("/admin/listings/$id/status", StatusBody(status, note), "PUT")
    }
    override suspend fun savePlace(place: Place) { send("PUT", "/admin/places/${place.id}", AppJson.encodeToString(place).toByteArray()) }
    override suspend fun deletePlace(id: String) { send("DELETE", "/admin/places/$id") }
    override suspend fun saveSettings(settings: AppSettings) { send("PUT", "/admin/config", AppJson.encodeToString(settings).toByteArray()) }
    override suspend fun changeLog(): List<LogEntry> = get<LogBody>("/admin/log").entries

    override suspend fun askSaathi(messages: List<ChatMessage>, city: String): String? = try {
        decode<ReplyBody>(send("POST", "/ai", AppJson.encodeToString(AiBody(messages, city)).toByteArray(), timeout = 60_000)).reply
    } catch (e: ApiException) {
        if (e.status == 503) null else throw e
    }
}
