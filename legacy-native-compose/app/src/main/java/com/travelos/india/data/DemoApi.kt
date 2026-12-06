// Demo mode: the same rules as the server, with everything saved in one JSON file on the phone.
package com.travelos.india.data

import com.travelos.india.core.estimateTotal
import com.travelos.india.core.nextStatuses
import com.travelos.india.core.validateBooking
import com.travelos.india.core.validateListing
import com.travelos.india.core.validateRegistration
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable private data class DemoUser(val user: User, val salt: String = "", val hash: String = "")

@Serializable private data class DemoState(
    val users: List<DemoUser>, val listings: List<Listing>, val bookings: List<Booking> = emptyList(),
    val places: List<Place> = emptyList(), val settings: AppSettings = AppSettings(), val log: List<LogEntry> = emptyList(),
)

/** [token] is the signed-in demo user's id. */
class DemoApi(private val dir: File, private val defaults: AppSettings, private val token: () -> String?) : TravelApi {
    override val isDemo = true
    private val file = File(dir, "demo.json")
    private val lock = Mutex()
    private var cached: DemoState? = null

    private fun fresh() = DemoState(users = DemoSeed.users.map { DemoUser(it) }, listings = DemoSeed.listings, settings = defaults)

    private fun load(): DemoState = cached ?: runCatching { AppJson.decodeFromString<DemoState>(file.readText()) }.getOrElse { fresh() }.also { cached = it }

    private fun store(state: DemoState) {
        cached = state
        dir.mkdirs()
        val temp = File(dir, "demo.json.tmp")
        temp.writeText(AppJson.encodeToString(state))
        if (!temp.renameTo(file)) { file.writeText(temp.readText()); temp.delete() }
    }

    private suspend fun <T> read(block: (DemoState) -> T): T = lock.withLock { withContext(Dispatchers.IO) { block(load()) } }

    private suspend fun <T> write(block: (DemoState) -> Pair<DemoState, T>): T = lock.withLock {
        withContext(Dispatchers.IO) {
            val (state, result) = block(load())
            store(state)
            result
        }
    }

    private fun DemoState.signedIn(): User = users.firstOrNull { it.user.id == token() }?.user ?: throw ApiException("Please sign in again", 401)
    private fun DemoState.owner(): User = signedIn().also { if (!it.isOwner) throw ApiException("Owner only", 403) }

    private fun DemoState.logged(who: User, action: String, entity: String, summary: String) =
        copy(log = (listOf(LogEntry(who.name, action, entity, summary, System.currentTimeMillis())) + log).take(100))

    private fun DemoState.withUser(user: User) = copy(users = users.map { if (it.user.id == user.id) it.copy(user = user) else it })

    private fun newId(prefix: String) = prefix + "_" + UUID.randomUUID().toString().replace("-", "").take(16)

    private fun hash(password: String, salt: String) =
        MessageDigest.getInstance("SHA-256").digest((salt + password).toByteArray()).joinToString("") { "%02x".format(it) }

    override suspend fun catalog(): Catalog = read { s -> Catalog(s.listings.filter { it.isPublic }, s.places, s.settings) }

    override suspend fun register(request: RegisterRequest): Session = write { s ->
        validateRegistration(request)?.let { throw ApiException(it, 400) }
        val mail = request.email.trim().lowercase()
        if (s.users.any { it.user.email == mail }) throw ApiException("This email already has an account. Please sign in.", 409)
        val role = if (request.role == "partner") "partner" else "traveller"
        val user = User(newId("usr"), mail, request.name.trim(), request.phone.trim(), request.country.trim(), role)
        val salt = UUID.randomUUID().toString()
        s.copy(users = s.users + DemoUser(user, salt, hash(request.password, salt))) to Session(user.id, user)
    }

    override suspend fun login(email: String, password: String): Session = read { s ->
        val found = s.users.firstOrNull { it.user.email == email.trim().lowercase() && it.hash.isNotBlank() && it.hash == hash(password, it.salt) }
            ?: throw ApiException("Wrong email or password", 401)
        Session(found.user.id, found.user)
    }

    /** One-tap sample accounts, available only in demo mode. */
    suspend fun demoSignIn(role: String): Session = read { s ->
        val id = when (role) { "owner" -> DemoSeed.OWNER; "partner" -> DemoSeed.PARTNER; else -> DemoSeed.TRAVELLER }
        val user = s.users.firstOrNull { it.user.id == id }?.user ?: throw ApiException("Demo account was deleted. Reset demo data.")
        Session(user.id, user)
    }

    suspend fun reset() { write { fresh() to Unit } }

    override suspend fun me(): User = read { it.signedIn() }

    override suspend fun becomePartner(phone: String): User = write { s ->
        val me = s.signedIn()
        if (me.role != "traveller") return@write s to me
        if (phone.trim().length < 6) throw ApiException("Enter a valid phone number", 400)
        val updated = me.copy(role = "partner", phone = phone.trim())
        s.withUser(updated) to updated
    }

    override suspend fun claimOwner(code: String): User = throw ApiException("In demo mode use the Demo Owner button on the sign-in screen.")

    override suspend fun deleteAccount() = write { s ->
        val me = s.signedIn()
        s.copy(
            users = s.users.filterNot { it.user.id == me.id },
            listings = s.listings.filterNot { it.ownerId == me.id },
            bookings = s.bookings.filterNot { it.userId == me.id || it.partnerId == me.id },
        ) to Unit
    }

    override suspend fun myListings(): List<Listing> = read { s -> val me = s.signedIn(); s.listings.filter { it.ownerId == me.id } }

    override suspend fun saveListing(listing: Listing): Listing = write { s ->
        val me = s.signedIn()
        if (!me.isPartner) throw ApiException("Create a partner account to add a listing", 403)
        validateListing(listing)?.let { throw ApiException(it, 400) }
        val now = System.currentTimeMillis()
        if (listing.id.isBlank()) {
            val created = listing.copy(id = newId("lst"), ownerId = me.id, status = if (me.isOwner) "approved" else "pending", demo = false, updatedAt = now)
            s.copy(listings = listOf(created) + s.listings).logged(me, "create", "listing", created.title) to created
        } else {
            val old = s.listings.firstOrNull { it.id == listing.id && (it.ownerId == me.id || me.isOwner) } ?: throw ApiException("Listing not found", 404)
            val needsReview = !me.isOwner && (listing.type != old.type || listing.title != old.title || listing.city != old.city ||
                listing.phone != old.phone || listing.description != old.description || listing.photos != old.photos ||
                listing.tags != old.tags || listing.details != old.details)
            val status = when { old.status == "hidden" -> "hidden"; needsReview -> "pending"; else -> old.status }
            val updated = listing.copy(ownerId = old.ownerId, status = status, reviewNote = old.reviewNote, demo = old.demo, updatedAt = now)
            s.copy(listings = s.listings.map { if (it.id == old.id) updated else it }).logged(me, "update", "listing", updated.title) to updated
        }
    }

    override suspend fun deleteListing(id: String) = write { s ->
        val me = s.signedIn()
        val old = s.listings.firstOrNull { it.id == id && (it.ownerId == me.id || me.isOwner) } ?: throw ApiException("Listing not found", 404)
        s.copy(listings = s.listings - old).logged(me, "delete", "listing", old.title) to Unit
    }

    override suspend fun uploadPhoto(jpeg: ByteArray): String = withContext(Dispatchers.IO) {
        val folder = File(dir, "photos").apply { mkdirs() }
        val target = File(folder, "${UUID.randomUUID()}.jpg")
        target.writeBytes(jpeg)
        "file://" + target.absolutePath
    }

    override suspend fun createBooking(request: BookingRequest): Booking = write { s ->
        val me = s.signedIn()
        validateBooking(request)?.let { throw ApiException(it, 400) }
        val listing = s.listings.firstOrNull { it.id == request.listingId && it.isPublic } ?: throw ApiException("This listing is no longer available", 404)
        val booking = Booking(
            id = newId("bkg"), tripId = request.tripId, listingId = listing.id, listingTitle = listing.title, listingType = listing.type,
            city = listing.city, date = request.date, endDate = request.endDate, guests = request.guests, units = request.units,
            contactName = request.contactName.trim(), contactPhone = request.contactPhone.trim(), contactEmail = request.contactEmail.trim(),
            nationality = request.nationality.trim(), pickup = request.pickup.trim(), notes = request.notes.trim(), price = listing.price,
            unit = listing.unit, total = estimateTotal(listing.price, listing.unit, request.date, request.endDate, request.guests, request.units),
            createdAt = System.currentTimeMillis(), userId = me.id, partnerId = listing.ownerId,
        )
        s.copy(bookings = listOf(booking) + s.bookings) to booking
    }

    override suspend fun bookings(asRole: String): List<Booking> = read { s ->
        val me = s.signedIn()
        when (asRole) {
            "owner" -> { s.owner(); s.bookings }
            "partner" -> s.bookings.filter { it.partnerId == me.id }
            else -> s.bookings.filter { it.userId == me.id }
        }
    }

    override suspend fun setBookingStatus(id: String, status: String, note: String): Booking = write { s ->
        val me = s.signedIn()
        val old = s.bookings.firstOrNull { it.id == id } ?: throw ApiException("Booking not found", 404)
        val traveller = old.userId == me.id
        val seller = old.partnerId == me.id || me.isOwner
        if (!traveller && !seller) throw ApiException("Booking not found", 404)
        val allowed = (if (traveller) nextStatuses(old.status, false) else emptyList()) + (if (seller) nextStatuses(old.status, true) else emptyList())
        if (status !in allowed) throw ApiException("A ${old.status} booking cannot be marked $status", 409)
        val updated = old.copy(status = status, partnerNote = if (seller && note.isNotBlank()) note else old.partnerNote)
        s.copy(bookings = s.bookings.map { if (it.id == id) updated else it }).logged(me, status, "booking", old.listingTitle) to updated
    }

    override suspend fun adminListings(): List<Listing> = read { s -> s.owner(); s.listings.sortedByDescending { it.status == "pending" } }

    override suspend fun reviewListing(id: String, status: String, note: String) = write { s ->
        val me = s.owner()
        val old = s.listings.firstOrNull { it.id == id } ?: throw ApiException("Listing not found", 404)
        val updated = old.copy(status = status, reviewNote = note, updatedAt = System.currentTimeMillis())
        s.copy(listings = s.listings.map { if (it.id == id) updated else it }).logged(me, status, "listing", old.title) to Unit
    }

    override suspend fun savePlace(place: Place) = write { s ->
        val me = s.owner()
        if (place.name.trim().length < 2 || place.state.trim().length < 2) throw ApiException("Enter the place name and state", 400)
        s.copy(places = s.places.filterNot { it.id == place.id } + place).logged(me, "save", "place", place.name) to Unit
    }

    override suspend fun deletePlace(id: String) = write { s ->
        val me = s.owner()
        s.copy(places = s.places.filterNot { it.id == id }).logged(me, "delete", "place", id) to Unit
    }

    override suspend fun saveSettings(settings: AppSettings) = write { s ->
        val me = s.owner()
        s.copy(settings = settings).logged(me, "save", "config", "settings") to Unit
    }

    override suspend fun changeLog(): List<LogEntry> = read { s -> s.owner(); s.log }

    override suspend fun askSaathi(messages: List<ChatMessage>, city: String): String? = null
}
