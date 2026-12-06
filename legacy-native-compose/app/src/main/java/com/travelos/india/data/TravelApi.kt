// Everything the app asks of a server. CloudApi talks to Cloudflare; DemoApi keeps it all on the phone.
package com.travelos.india.data

class ApiException(message: String, val status: Int = 0) : Exception(message)

interface TravelApi {
    val isDemo: Boolean

    suspend fun catalog(): Catalog
    suspend fun register(request: RegisterRequest): Session
    suspend fun login(email: String, password: String): Session
    suspend fun me(): User
    suspend fun becomePartner(phone: String): User
    suspend fun claimOwner(code: String): User
    suspend fun deleteAccount()

    suspend fun myListings(): List<Listing>
    suspend fun saveListing(listing: Listing): Listing
    suspend fun deleteListing(id: String)
    suspend fun uploadPhoto(jpeg: ByteArray): String

    suspend fun createBooking(request: BookingRequest): Booking
    /** asRole: "traveller" (my trips), "partner" (requests for my listings) or "owner" (all). */
    suspend fun bookings(asRole: String): List<Booking>
    suspend fun setBookingStatus(id: String, status: String, note: String): Booking

    suspend fun adminListings(): List<Listing>
    suspend fun reviewListing(id: String, status: String, note: String)
    suspend fun savePlace(place: Place)
    /** Removes the owner's edit. A bundled place returns to its original text; an added place disappears. */
    suspend fun deletePlace(id: String)
    suspend fun saveSettings(settings: AppSettings)
    suspend fun changeLog(): List<LogEntry>

    /** Live AI answer, or null when it is not switched on. */
    suspend fun askSaathi(messages: List<ChatMessage>, city: String): String?
}
