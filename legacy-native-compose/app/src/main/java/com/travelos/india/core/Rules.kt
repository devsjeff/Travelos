// Price, booking and input rules. The Cloudflare Worker enforces the same ones; keep both in step.
package com.travelos.india.core

import com.travelos.india.data.BookingRequest
import com.travelos.india.data.Listing
import com.travelos.india.data.RegisterRequest
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.roundToInt

val LISTING_TYPES = listOf("package", "hotel", "restaurant", "cab", "guide")

fun typeLabel(type: String) = when (type) {
    "package" -> "Package"
    "hotel" -> "Stay"
    "restaurant" -> "Food"
    "cab" -> "Cab"
    "guide" -> "Guide"
    else -> type
}

fun typeEmoji(type: String) = when (type) {
    "package" -> "🧳"
    "hotel" -> "🏨"
    "restaurant" -> "🍛"
    "cab" -> "🚕"
    "guide" -> "🧑‍🏫"
    else -> "📍"
}

fun partnerLabel(type: String) = when (type) {
    "package" -> "Travel agency"
    "hotel" -> "Hotel / homestay"
    "restaurant" -> "Restaurant"
    "cab" -> "Cab / driver"
    "guide" -> "Local guide"
    else -> type
}

fun unitsFor(type: String) = when (type) {
    "package" -> listOf("person", "trip")
    "hotel" -> listOf("night")
    "restaurant" -> listOf("person")
    "cab" -> listOf("day", "km", "trip")
    "guide" -> listOf("day", "person")
    else -> listOf("person")
}

fun unitLabel(unit: String) = when (unit) {
    "person" -> "per person"
    "night" -> "per room / night"
    "day" -> "per day"
    "km" -> "per km"
    "trip" -> "per trip"
    else -> unit
}

/** Hotels and day-hire services need a "to" date. */
fun needsEndDate(type: String, unit: String) = type == "hotel" || unit == "day"

/** Label for the rooms/vehicles counter, or null when it does not apply. */
fun unitsCounterLabel(type: String) = when (type) {
    "hotel" -> "Rooms"
    "cab" -> "Vehicles"
    else -> null
}

private fun isoFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC"); isLenient = false }

fun parseDay(value: String): Long? {
    if (!value.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) return null
    return runCatching { isoFormat().parse(value)?.time }.getOrNull()
}

fun formatDay(millis: Long): String = isoFormat().format(Date(millis))

fun addDays(day: String, days: Int): String = parseDay(day)?.let { formatDay(it + days * 86_400_000L) } ?: day

/** Today in the phone's own time zone, as yyyy-MM-dd. */
fun today(): String {
    val now = Calendar.getInstance()
    return String.format(Locale.US, "%04d-%02d-%02d", now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH))
}

fun prettyDay(day: String): String {
    val millis = parseDay(day) ?: return day
    return SimpleDateFormat("d MMM yyyy", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(millis))
}

/** Estimate for a booking in INR. 0 means "partner will quote". */
fun estimateTotal(price: Int, unit: String, date: String, endDate: String, guests: Int, units: Int): Int {
    if (price == 0) return 0
    val start = parseDay(date) ?: return 0
    val end = if (endDate.isBlank()) start else parseDay(endDate) ?: start
    val gap = max(0, ((end - start) / 86_400_000.0).roundToInt())
    return when (unit) {
        "person" -> price * guests
        "night" -> price * max(1, gap) * units
        "day" -> price * (gap + 1) * units
        "trip" -> price * units
        else -> 0
    }
}

fun nextStatuses(status: String, asSeller: Boolean): List<String> = when {
    asSeller && status == "requested" -> listOf("confirmed", "declined")
    asSeller && status == "confirmed" -> listOf("completed", "cancelled")
    !asSeller && (status == "requested" || status == "confirmed") -> listOf("cancelled")
    else -> emptyList()
}

private val PHONE = Regex("^\\+?[0-9][0-9 -]{5,17}$")
private val EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

fun validateRegistration(r: RegisterRequest): String? = when {
    r.name.trim().length < 2 -> "Enter your name"
    !EMAIL.matches(r.email.trim()) -> "Enter a valid email address"
    r.password.length < 8 -> "Password needs at least 8 characters"
    r.role == "partner" && !PHONE.matches(r.phone.trim()) -> "Partners need a valid phone number"
    r.phone.isNotBlank() && !PHONE.matches(r.phone.trim()) -> "Enter a valid phone number"
    else -> null
}

fun validateListing(l: Listing): String? = when {
    l.type !in LISTING_TYPES -> "Choose what you are listing"
    l.title.trim().length < 3 -> "Name needs at least 3 letters"
    l.title.length > 80 -> "Name is too long"
    l.city.trim().length < 2 -> "Enter the city"
    l.price < 0 || l.price > 10_000_000 -> "Check the price"
    l.unit !in unitsFor(l.type) -> "Choose how the price is counted"
    !PHONE.matches(l.phone.trim()) -> "Enter a valid business phone number"
    l.description.length > 1500 -> "Description is too long"
    l.photos.size > 8 -> "At most 8 photos"
    else -> null
}

fun validateBooking(r: BookingRequest): String? {
    val start = parseDay(r.date) ?: return "Choose a date"
    return when {
        start < parseDay(today())!! -> "The date is in the past"
        r.endDate.isNotBlank() && (parseDay(r.endDate) ?: 0L) < start -> "End date must be after the start date"
        r.guests !in 1..50 -> "Guests must be between 1 and 50"
        r.units !in 1..20 -> "Check rooms or vehicles"
        r.contactName.trim().length < 2 -> "Enter your name"
        !PHONE.matches(r.contactPhone.trim()) -> "Enter your phone number with country code"
        r.contactEmail.isNotBlank() && !EMAIL.matches(r.contactEmail.trim()) -> "Check your email address"
        else -> null
    }
}

fun inr(amount: Int): String = "₹" + NumberFormat.getIntegerInstance(Locale("en", "IN")).format(amount)

/** Money in the user's chosen currency. USD is only an estimate from the owner's rate. */
fun money(amountInr: Int, currency: String, usdRate: Double): String {
    if (currency != "USD") return inr(amountInr)
    return "≈ $" + NumberFormat.getIntegerInstance(Locale.US).format((amountInr / usdRate).roundToInt())
}

// Sample cost per person per day (stay + local food + local travel), copied from the website. NOT real prices.
private val TIERS = mapOf(
    "hill" to listOf(1500, 3000, 7000), "snow" to listOf(2200, 4500, 9000), "temple" to listOf(1000, 2200, 5500),
    "beach" to listOf(1800, 3500, 9000), "heritage" to listOf(1300, 2800, 7000), "wildlife" to listOf(2500, 5500, 13000),
    "desert" to listOf(1800, 3800, 9500), "nature" to listOf(1800, 3500, 8500), "adventure" to listOf(1800, 3800, 8500),
    "island" to listOf(3500, 7000, 15000), "circuit" to listOf(1800, 3800, 9000), "city" to listOf(1300, 2800, 7000),
)

fun samplePerDay(type: String, tier: Int): Int = (TIERS[type] ?: TIERS.getValue("city"))[tier.coerceIn(0, 2)]

fun sampleRange(type: String, tier: Int, days: Int, people: Int): Pair<Int, Int> {
    val total = samplePerDay(type, tier) * days * people
    fun round(value: Double) = (value / 100).roundToInt() * 100
    return round(total * 0.85) to round(total * 1.15)
}

/** Simple day plan built from a place's highlights, like the website does. */
fun samplePlan(highlights: List<String>, days: Int): List<String> {
    if (days <= 1) return listOf((highlights.take(3)).joinToString(" + ").ifBlank { "Explore the area" })
    val middle = if (days >= 3) (2..days - 1).toList() else (1..days).toList()
    val perDay = max(1, (highlights.size + middle.size - 1) / middle.size)
    return (1..days).map { day ->
        val parts = mutableListOf<String>()
        if (day == 1) parts += "Reach & check in"
        val index = middle.indexOf(day)
        if (index >= 0) parts += highlights.drop(index * perDay).take(perDay)
        if (day == days) parts += "Shopping, check out, return"
        "Day $day: " + parts.joinToString(" + ").ifBlank { "Free day to explore" }
    }
}
