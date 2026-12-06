// One state holder for the whole app. Screens read [state] and call the actions here.
package com.travelos.india.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.travelos.india.BuildConfig
import com.travelos.india.core.addDays
import com.travelos.india.core.needsEndDate
import com.travelos.india.core.today
import com.travelos.india.data.ApiException
import com.travelos.india.data.AppSettings
import com.travelos.india.data.Booking
import com.travelos.india.data.BookingRequest
import com.travelos.india.data.Catalog
import com.travelos.india.data.ChatMessage
import com.travelos.india.data.CloudApi
import com.travelos.india.data.Contact
import com.travelos.india.data.DemoApi
import com.travelos.india.data.Listing
import com.travelos.india.data.LocalStore
import com.travelos.india.data.LogEntry
import com.travelos.india.data.Place
import com.travelos.india.data.RegisterRequest
import com.travelos.india.data.SaathiGuide
import com.travelos.india.data.Session
import com.travelos.india.data.TravelApi
import com.travelos.india.data.TripItem
import com.travelos.india.data.User
import com.travelos.india.data.compressPhoto
import com.travelos.india.data.mergePlaces
import java.io.File
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val demo: Boolean,
    val user: User? = null,
    val listings: List<Listing> = emptyList(),
    val places: List<Place> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val myListings: List<Listing> = emptyList(),
    val myBookings: List<Booking> = emptyList(),
    val partnerBookings: List<Booking> = emptyList(),
    val adminListings: List<Listing> = emptyList(),
    val allBookings: List<Booking> = emptyList(),
    val log: List<LogEntry> = emptyList(),
    val trip: List<TripItem> = emptyList(),
    val currency: String = "INR",
    val light: Boolean = false,
    val accent: String = "classic",
    val contact: Contact = Contact(),
    val emergency: Contact = Contact(),
    val chat: List<ChatMessage> = emptyList(),
    val chatBusy: Boolean = false,
    val liveAi: Boolean = false,
    val busy: Int = 0,
    val offline: Boolean = false,
) {
    val visiblePlaces: List<Place> get() = places.filterNot { it.hidden }
    fun listing(id: String): Listing? = listings.firstOrNull { it.id == id }
    fun money(amount: Int) = com.travelos.india.core.money(amount, currency, settings.rate)
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val baseUrl = BuildConfig.API_BASE_URL
    private val store = LocalStore(app, if (baseUrl.isBlank()) "demo" else baseUrl.hashCode().toString())
    private val defaults = store.defaultSettings()
    private val demoApi: DemoApi? =
        if (baseUrl.isBlank()) DemoApi(File(app.filesDir, "demo"), defaults) { store.session?.token } else null
    private val api: TravelApi = demoApi ?: CloudApi(baseUrl) { store.session?.token }
    private var seed: List<Place> = emptyList()
    private var edits: List<Place> = emptyList()

    var state by mutableStateOf(
        UiState(
            demo = api.isDemo, user = store.session?.user, trip = store.trip, currency = store.currency, light = store.light,
            accent = store.accent, contact = store.contact, emergency = store.emergency, chat = store.chat, settings = defaults,
        ),
    )
        private set

    private val messageChannel = Channel<String>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    init {
        viewModelScope.launch {
            seed = withContext(Dispatchers.IO) { store.seedPlaces() }
            val cache = withContext(Dispatchers.IO) { store.cachedCatalog() }
            if (cache != null) apply(cache) else state = state.copy(places = seed)
            refresh()
        }
    }

    fun say(message: String) { messageChannel.trySend(message) }

    /** Runs a server action with a busy indicator and shows any problem to the user. */
    private fun action(done: String? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            state = state.copy(busy = state.busy + 1)
            try {
                block()
                done?.let(::say)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (e.status == 401 && state.user != null) clearSession()
                say(e.message ?: "Something went wrong")
            } catch (e: Exception) {
                say("Something went wrong. Please try again.")
            } finally {
                state = state.copy(busy = (state.busy - 1).coerceAtLeast(0))
            }
        }
    }

    private fun apply(catalog: Catalog) {
        edits = catalog.places
        val c = catalog.config
        val settings = c.copy(
            whatsapp = c.whatsapp.ifBlank { defaults.whatsapp }, phone = c.phone.ifBlank { defaults.phone },
            announcement = c.announcement.ifBlank { defaults.announcement },
        )
        state = state.copy(listings = catalog.listings, places = mergePlaces(seed, edits), settings = settings)
    }

    private suspend fun loadCatalog() {
        try {
            val catalog = api.catalog()
            apply(catalog)
            val trip = state.trip.filter { item -> catalog.listings.any { it.id == item.listingId } }
            if (trip.size != state.trip.size) setTrip(trip)
            withContext(Dispatchers.IO) { store.cacheCatalog(catalog) }
            state = state.copy(offline = false)
        } catch (e: ApiException) {
            state = state.copy(offline = true)
            throw e
        }
    }

    private suspend fun loadMine() {
        val user = state.user ?: return
        state = state.copy(myBookings = api.bookings("traveller"))
        if (user.isPartner) state = state.copy(myListings = api.myListings(), partnerBookings = api.bookings("partner"))
        if (user.isOwner) state = state.copy(adminListings = api.adminListings(), allBookings = api.bookings("owner"), log = api.changeLog())
    }

    fun refresh() = action {
        loadCatalog()
        if (state.user != null) {
            val me = api.me()
            setSession(Session(store.session?.token.orEmpty(), me))
            loadMine()
        }
    }

    /* ---------- account ---------- */

    private fun setSession(session: Session) {
        store.session = session
        state = state.copy(user = session.user)
    }

    private fun clearSession() {
        store.session = null
        state = state.copy(
            user = null, myListings = emptyList(), myBookings = emptyList(), partnerBookings = emptyList(),
            adminListings = emptyList(), allBookings = emptyList(), log = emptyList(),
        )
    }

    private fun signedIn(session: Session, onDone: () -> Unit) {
        setSession(session)
        val user = session.user
        if (state.contact.name.isBlank()) saveContact(Contact(user.name, user.phone, user.email, user.country))
        onDone()
    }

    fun signIn(email: String, password: String, onDone: () -> Unit) = action("Welcome back") {
        signedIn(api.login(email, password), onDone)
        loadMine()
    }

    fun register(request: RegisterRequest, onDone: () -> Unit) = action("Account created") {
        signedIn(api.register(request), onDone)
        loadMine()
    }

    fun demoSignIn(role: String, onDone: () -> Unit) = action {
        val demo = demoApi ?: return@action
        setSession(demo.demoSignIn(role))
        val user = state.user!!
        if (role == "traveller") saveContact(Contact(user.name.substringBefore(" ("), user.phone, user.email, user.country))
        loadMine()
        onDone()
    }

    fun signOut() { clearSession(); forgetPersonalDetails(); say("Signed out") }

    /** So the next person using this phone does not see the last person's details or chat. */
    private fun forgetPersonalDetails() {
        saveContact(Contact())
        setChat(emptyList())
    }

    fun deleteAccount(onDone: () -> Unit) = action("Account deleted") {
        api.deleteAccount()
        clearSession()
        forgetPersonalDetails()
        store.emergency = Contact()
        state = state.copy(emergency = Contact())
        setTrip(emptyList())
        loadCatalog()
        onDone()
    }

    fun becomePartner(phone: String, onDone: () -> Unit) = action("You are now a partner. Add your first listing.") {
        setSession(Session(store.session?.token.orEmpty(), api.becomePartner(phone)))
        loadMine()
        onDone()
    }

    fun claimOwner(code: String, onDone: () -> Unit) = action("Owner access granted") {
        setSession(Session(store.session?.token.orEmpty(), api.claimOwner(code)))
        loadMine()
        onDone()
    }

    fun resetDemo() = action("Demo data reset") {
        demoApi?.reset()
        clearSession()
        setTrip(emptyList())
        loadCatalog()
    }

    /* ---------- partner listings ---------- */

    fun saveListing(listing: Listing, onDone: () -> Unit) = action {
        val saved = api.saveListing(listing)
        say(if (saved.status == "pending") "Saved. It will show to travellers after the owner checks it." else "Saved")
        loadCatalog()
        loadMine()
        onDone()
    }

    fun deleteListing(id: String, onDone: () -> Unit = {}) = action("Listing deleted") {
        api.deleteListing(id)
        loadCatalog()
        loadMine()
        onDone()
    }

    fun uploadPhoto(uri: Uri, onUrl: (String) -> Unit) = action {
        val bytes = withContext(Dispatchers.IO) { compressPhoto(getApplication(), uri) }
        onUrl(api.uploadPhoto(bytes))
    }

    /* ---------- bookings and My Trip ---------- */

    fun createBooking(request: BookingRequest, onDone: () -> Unit) = action {
        api.createBooking(request)
        saveContact(Contact(request.contactName, request.contactPhone, request.contactEmail, request.nationality))
        loadMine()
        onDone()
    }

    private fun setTrip(items: List<TripItem>) {
        store.trip = items
        state = state.copy(trip = items)
    }

    fun addToTrip(listing: Listing) {
        if (state.trip.any { it.listingId == listing.id }) return say("Already in My Trip")
        val start = state.trip.firstOrNull()?.date ?: addDays(today(), 14)
        val end = if (needsEndDate(listing.type, listing.unit)) addDays(start, 2) else ""
        setTrip(state.trip + TripItem(listing.id, start, end))
        say("Added to My Trip")
    }

    fun updateTripItem(item: TripItem) = setTrip(state.trip.map { if (it.listingId == item.listingId) item else it })
    fun removeTripItem(id: String) = setTrip(state.trip.filterNot { it.listingId == id })

    /** Requests every item in My Trip under one trip id. Items that fail stay in the basket. */
    fun requestTrip(contact: Contact, pickup: String, notes: String, onDone: () -> Unit) = action {
        saveContact(contact)
        val tripId = "trip_" + UUID.randomUUID().toString().take(8)
        var sent = 0
        var problem: String? = null
        for (item in state.trip) {
            try {
                api.createBooking(
                    BookingRequest(
                        item.listingId, tripId, item.date, item.endDate, item.guests, item.units,
                        contact.name, contact.phone, contact.email, contact.nationality, pickup, notes,
                    ),
                )
                removeTripItem(item.listingId)
                sent++
            } catch (e: ApiException) {
                if (e.status == 401) throw e
                problem = "${state.listing(item.listingId)?.title ?: "One item"}: ${e.message}"
            }
        }
        loadMine()
        say(problem ?: "$sent request(s) sent. Watch them in My bookings.")
        if (problem == null) onDone()
    }

    fun setBookingStatus(id: String, status: String, note: String = "") = action("Booking $status") {
        api.setBookingStatus(id, status, note)
        loadMine()
    }

    /* ---------- owner ---------- */

    fun reviewListing(id: String, status: String, note: String = "") = action("Listing $status") {
        api.reviewListing(id, status, note)
        loadCatalog()
        loadMine()
    }

    fun savePlace(place: Place, onDone: () -> Unit) = action("Place saved") {
        api.savePlace(place)
        loadCatalog()
        loadMine()
        onDone()
    }

    fun deletePlace(id: String, onDone: () -> Unit) = action("Done") {
        api.deletePlace(id)
        loadCatalog()
        loadMine()
        onDone()
    }

    fun saveSettings(settings: AppSettings) = action("Settings saved") {
        api.saveSettings(settings)
        loadCatalog()
        loadMine()
    }

    /* ---------- preferences ---------- */

    fun setCurrency(value: String) { store.currency = value; state = state.copy(currency = value) }
    fun setLight(value: Boolean) { store.light = value; state = state.copy(light = value) }
    fun setAccent(value: String) { store.accent = value; state = state.copy(accent = value) }
    fun saveContact(value: Contact) { store.contact = value; state = state.copy(contact = value) }
    fun saveEmergency(value: Contact) { store.emergency = value; state = state.copy(emergency = value); say("Trusted contact saved") }

    /* ---------- Travel Saathi ---------- */

    private fun setChat(messages: List<ChatMessage>) {
        store.chat = messages
        state = state.copy(chat = messages)
    }

    fun clearChat() = setChat(emptyList())

    fun sendChat(text: String) {
        val question = text.trim()
        if (question.isEmpty() || state.chatBusy) return
        setChat(state.chat + ChatMessage("user", question))
        viewModelScope.launch {
            state = state.copy(chatBusy = true)
            val live = try {
                api.askSaathi(state.chat.takeLast(10), "")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            val reply = live ?: SaathiGuide.answer(question, state.visiblePlaces)
            setChat(state.chat + ChatMessage("assistant", reply))
            state = state.copy(chatBusy = false, liveAi = live != null)
        }
    }
}
