// Plain data shared by the screens, demo mode and the Cloudflare API.
package com.travelos.india.data

import kotlinx.serialization.Serializable

@Serializable data class User(val id: String = "", val email: String = "", val name: String = "", val phone: String = "", val country: String = "", val role: String = "traveller") {
    val isPartner get() = role == "partner" || role == "owner"
    val isOwner get() = role == "owner"
}

@Serializable data class Session(val token: String = "", val user: User = User())

@Serializable data class Listing(
    val id: String = "", val type: String = "hotel", val title: String = "", val city: String = "", val state: String = "",
    val description: String = "", val price: Int = 0, val unit: String = "night", val phone: String = "",
    val tags: List<String> = emptyList(), val details: Map<String, String> = emptyMap(), val photos: List<String> = emptyList(),
    val status: String = "approved", val active: Boolean = true, val reviewNote: String = "", val updatedAt: Long = 0,
    val demo: Boolean = false, val ownerId: String = "",
) {
    val isPublic get() = status == "approved" && active
}

@Serializable data class Booking(
    val id: String = "", val tripId: String = "", val listingId: String = "", val listingTitle: String = "", val listingType: String = "",
    val city: String = "", val date: String = "", val endDate: String = "", val guests: Int = 1, val units: Int = 1,
    val contactName: String = "", val contactPhone: String = "", val contactEmail: String = "", val nationality: String = "",
    val pickup: String = "", val notes: String = "", val price: Int = 0, val unit: String = "person", val total: Int = 0,
    val status: String = "requested", val partnerNote: String = "", val createdAt: Long = 0,
    val userId: String = "", val partnerId: String = "",
)

@Serializable data class BookingRequest(
    val listingId: String, val tripId: String = "", val date: String, val endDate: String = "", val guests: Int = 1, val units: Int = 1,
    val contactName: String, val contactPhone: String, val contactEmail: String = "", val nationality: String = "",
    val pickup: String = "", val notes: String = "",
)

@Serializable data class Place(
    val id: String = "", val name: String = "", val state: String = "", val type: String = "city", val bestMonths: String = "",
    val typicalDays: Int = 2, val highlights: List<String> = emptyList(), val note: String = "", val photo: String = "", val hidden: Boolean = false,
)

@Serializable data class AppSettings(
    val company: String = "Travel OS India", val whatsapp: String = "", val phone: String = "", val usdRate: String = "85",
    val announcement: String = "", val paymentLink: String = "", val upiId: String = "",
) {
    val rate: Double get() = usdRate.toDoubleOrNull()?.takeIf { it > 0 } ?: 85.0
}

@Serializable data class Catalog(val listings: List<Listing> = emptyList(), val places: List<Place> = emptyList(), val config: AppSettings = AppSettings())

@Serializable data class LogEntry(val who: String = "", val action: String = "", val entity: String = "", val summary: String = "", val at: Long = 0)

@Serializable data class TripItem(val listingId: String, val date: String, val endDate: String = "", val guests: Int = 2, val units: Int = 1)

@Serializable data class ChatMessage(val role: String, val content: String)

@Serializable data class RegisterRequest(val email: String, val password: String, val name: String, val phone: String = "", val country: String = "", val role: String = "traveller")
