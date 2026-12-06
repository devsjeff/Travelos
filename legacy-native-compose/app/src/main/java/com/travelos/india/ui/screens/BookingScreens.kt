// Booking form, My Trip (request everything together) and booking cards.
package com.travelos.india.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.travelos.india.core.addDays
import com.travelos.india.core.estimateTotal
import com.travelos.india.core.needsEndDate
import com.travelos.india.core.nextStatuses
import com.travelos.india.core.prettyDay
import com.travelos.india.core.today
import com.travelos.india.core.typeEmoji
import com.travelos.india.core.typeLabel
import com.travelos.india.core.unitLabel
import com.travelos.india.core.unitsCounterLabel
import com.travelos.india.core.validateBooking
import com.travelos.india.data.Booking
import com.travelos.india.data.BookingRequest
import com.travelos.india.data.Contact
import com.travelos.india.data.Listing
import com.travelos.india.data.TripItem
import com.travelos.india.data.coverRef
import com.travelos.india.ui.AppViewModel
import com.travelos.india.ui.Routes
import com.travelos.india.ui.UiState
import com.travelos.india.ui.components.Body
import com.travelos.india.ui.components.Chip
import com.travelos.india.ui.components.ChipRow
import com.travelos.india.ui.components.ConfirmDialog
import com.travelos.india.ui.components.DateField
import com.travelos.india.ui.components.EmptyState
import com.travelos.india.ui.components.Field
import com.travelos.india.ui.components.GhostButton
import com.travelos.india.ui.components.Note
import com.travelos.india.ui.components.Photo
import com.travelos.india.ui.components.PrimaryButton
import com.travelos.india.ui.components.Screen
import com.travelos.india.ui.components.SectionTitle
import com.travelos.india.ui.components.Stepper
import com.travelos.india.ui.components.Tag
import com.travelos.india.ui.components.TosCard
import com.travelos.india.ui.components.dial
import com.travelos.india.ui.components.openWeb
import com.travelos.india.ui.components.whatsApp
import com.travelos.india.ui.theme.Tos

@Composable
private fun ContactFields(contact: Contact, onChange: (Contact) -> Unit) {
    Field(contact.name, { onChange(contact.copy(name = it)) }, "Your name")
    Field(contact.phone, { onChange(contact.copy(phone = it)) }, "Phone with country code", keyboard = KeyboardType.Phone, placeholder = "+1 555 010 0100")
    Field(contact.email, { onChange(contact.copy(email = it)) }, "Email (optional)", keyboard = KeyboardType.Email)
    Field(contact.nationality, { onChange(contact.copy(nationality = it)) }, "Country you are from (optional)")
}

private fun totalText(state: UiState, total: Int) = if (total == 0) "Partner will quote" else state.money(total)

@Composable
fun BookScreen(viewModel: AppViewModel, id: String, go: (String) -> Unit, back: () -> Unit) {
    val state = viewModel.state
    val listing = state.listing(id)
    if (listing == null) {
        Screen("Book", back) { EmptyState("📭", "This listing is not available any more.") }
        return
    }
    if (state.user == null) {
        Screen("Book", back) {
            EmptyState("🔐", "Sign in to send a booking request, so you can follow the reply.", "Sign in or create account") { go(Routes.auth()) }
        }
        return
    }
    val saved = state.trip.firstOrNull { it.listingId == id }
    val withEnd = needsEndDate(listing.type, listing.unit)
    var date by rememberSaveable { mutableStateOf(saved?.date ?: addDays(today(), 7)) }
    var endDate by rememberSaveable { mutableStateOf(saved?.endDate ?: if (withEnd) addDays(today(), 9) else "") }
    var guests by rememberSaveable { mutableIntStateOf(saved?.guests ?: 2) }
    var units by rememberSaveable { mutableIntStateOf(saved?.units ?: 1) }
    var name by rememberSaveable { mutableStateOf(state.contact.name) }
    var phone by rememberSaveable { mutableStateOf(state.contact.phone) }
    var email by rememberSaveable { mutableStateOf(state.contact.email) }
    var nationality by rememberSaveable { mutableStateOf(state.contact.nationality) }
    var pickup by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }

    Screen("Book ${typeLabel(listing.type).lowercase()}", back) {
        TosCard {
            Text("${typeEmoji(listing.type)} ${listing.title}", style = MaterialTheme.typography.titleMedium, color = Tos.c.text)
            Note("📍 ${listing.city} · " + if (listing.price == 0) "Price on request" else "${state.money(listing.price)} ${unitLabel(listing.unit)}")
        }
        DateField(if (listing.type == "hotel") "Check-in" else "Date", date) {
            date = it
            if (withEnd && endDate < it) endDate = addDays(it, 1)
        }
        if (withEnd) DateField(if (listing.type == "hotel") "Check-out" else "Until", endDate, date) { endDate = it }
        Stepper("👥 Guests", guests, 1, 50) { guests = it }
        unitsCounterLabel(listing.type)?.let { label -> Stepper(label, units, 1, 20) { units = it } }

        SectionTitle("Your details")
        ContactFields(Contact(name, phone, email, nationality)) { name = it.name; phone = it.phone; email = it.email; nationality = it.nationality }
        if (listing.type == "cab" || listing.type == "package") {
            Field(pickup, { pickup = it }, "Pickup point", placeholder = "e.g. Delhi T3 arrivals, flight number")
        }
        Field(notes, { notes = it }, "Anything the partner should know", singleLine = false)

        val total = estimateTotal(listing.price, listing.unit, date, endDate, guests, units)
        TosCard(highlight = true) {
            Note("Estimated total")
            Text(totalText(state, total), style = MaterialTheme.typography.headlineSmall, color = Tos.c.accent)
            Note("You pay nothing now. The partner confirms availability and the final price first.")
        }
        PrimaryButton("Send booking request", enabled = state.busy == 0) {
            val request = BookingRequest(listing.id, "", date, if (withEnd) endDate else "", guests, units, name, phone, email, nationality, pickup, notes)
            val problem = validateBooking(request)
            if (problem != null) viewModel.say(problem) else viewModel.createBooking(request) {
                viewModel.removeTripItem(listing.id)
                viewModel.say("Request sent. Watch for the reply in My bookings.")
                go(Routes.trip(1))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripScreen(viewModel: AppViewModel, go: (String) -> Unit, startTab: Int) {
    val state = viewModel.state
    var tab by rememberSaveable(startTab) { mutableIntStateOf(startTab) }

    Screen("🧭 Plan", subtitle = "Collect pickup, stay, food, cab and guide, then request them together.") {
        ChipRow(listOf(0, 1), tab, { if (it == 0) "🧳 My Trip (${state.trip.size})" else "📒 My bookings (${state.myBookings.size})" }) { tab = it }
        if (tab == 1) {
            when {
                state.user == null -> EmptyState("🔐", "Sign in to see your bookings.", "Sign in") { go(Routes.auth()) }
                state.myBookings.isEmpty() -> EmptyState("📒", "No bookings yet.", "Browse packages") { go(Routes.explore(1)) }
                else -> {
                    GhostButton("🔄 Refresh", Modifier.fillMaxWidth()) { viewModel.refresh() }
                    state.myBookings.forEach { BookingCard(viewModel, it, asSeller = false) }
                }
            }
            return@Screen
        }

        val items = state.trip.mapNotNull { item -> state.listing(item.listingId)?.let { item to it } }
        if (items.isEmpty()) {
            EmptyState("🧳", "Your trip is empty. Start with an airport pickup and a place to sleep.")
        } else {
            items.forEach { (item, listing) -> TripCard(viewModel, item, listing) }
        }

        val have = items.map { it.second.type }.toSet()
        val missing = listOf("cab" to 4, "hotel" to 2, "restaurant" to 3, "guide" to 5, "package" to 1).filter { it.first !in have }
        if (missing.isNotEmpty()) {
            SectionTitle("Add to your trip")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                missing.forEach { (type, index) -> Chip("➕ ${typeEmoji(type)} ${typeLabel(type)}") { go(Routes.explore(index)) } }
            }
        }
        if (items.isEmpty()) return@Screen

        val totals = items.map { (item, listing) -> estimateTotal(listing.price, listing.unit, item.date, item.endDate, item.guests, item.units) }
        TosCard(highlight = true) {
            Note("Estimated trip total")
            Text(state.money(totals.sum()), style = MaterialTheme.typography.headlineSmall, color = Tos.c.accent)
            if (totals.any { it == 0 }) Note("Some items will be quoted by the partner and are not included.")
        }
        if (state.user == null) {
            PrimaryButton("Sign in to send requests") { go(Routes.auth()) }
            return@Screen
        }
        var name by rememberSaveable { mutableStateOf(state.contact.name) }
        var phone by rememberSaveable { mutableStateOf(state.contact.phone) }
        var email by rememberSaveable { mutableStateOf(state.contact.email) }
        var nationality by rememberSaveable { mutableStateOf(state.contact.nationality) }
        var pickup by rememberSaveable { mutableStateOf("") }
        var notes by rememberSaveable { mutableStateOf("") }
        SectionTitle("Your details")
        ContactFields(Contact(name, phone, email, nationality)) { name = it.name; phone = it.phone; email = it.email; nationality = it.nationality }
        Field(pickup, { pickup = it }, "Arrival / pickup (optional)", placeholder = "e.g. Delhi T3, 11:40 pm, flight number")
        Field(notes, { notes = it }, "Notes for the partners (optional)", singleLine = false)
        PrimaryButton("Send ${items.size} request(s)", enabled = state.busy == 0) {
            val problem = items.firstNotNullOfOrNull { (item, listing) ->
                validateBooking(BookingRequest(item.listingId, "", item.date, item.endDate, item.guests, item.units, name, phone, email, nationality))
                    ?.let { "${listing.title}: $it" }
            }
            if (problem != null) viewModel.say(problem)
            else viewModel.requestTrip(Contact(name, phone, email, nationality), pickup, notes) { tab = 1 }
        }
        Note("Each partner confirms separately. You pay nothing now.")
    }
}

@Composable
private fun TripCard(viewModel: AppViewModel, item: TripItem, listing: Listing) {
    val state = viewModel.state
    val withEnd = needsEndDate(listing.type, listing.unit)
    TosCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Photo(listing.coverRef(), Modifier.width(76.dp), height = 62.dp, radius = 12.dp)
            Column(Modifier.weight(1f)) {
                Text("${typeEmoji(listing.type)} ${listing.title}", style = MaterialTheme.typography.titleSmall, color = Tos.c.text)
                Note("📍 ${listing.city}")
            }
            GhostButton("✕", color = Tos.c.red) { viewModel.removeTripItem(item.listingId) }
        }
        DateField(if (listing.type == "hotel") "Check-in" else "Date", item.date) {
            viewModel.updateTripItem(item.copy(date = it, endDate = if (withEnd && item.endDate < it) addDays(it, 1) else item.endDate))
        }
        if (withEnd) DateField(if (listing.type == "hotel") "Check-out" else "Until", item.endDate, item.date) { viewModel.updateTripItem(item.copy(endDate = it)) }
        Stepper("👥 Guests", item.guests, 1, 50) { viewModel.updateTripItem(item.copy(guests = it)) }
        unitsCounterLabel(listing.type)?.let { label -> Stepper(label, item.units, 1, 20) { viewModel.updateTripItem(item.copy(units = it)) } }
        Text(
            totalText(state, estimateTotal(listing.price, listing.unit, item.date, item.endDate, item.guests, item.units)),
            style = MaterialTheme.typography.titleMedium, color = Tos.c.accent,
        )
    }
}

private fun statusColor(status: String, tos: com.travelos.india.ui.theme.TosColors) = when (status) {
    "confirmed", "completed" -> tos.green
    "declined", "cancelled" -> tos.red
    else -> tos.saffron
}

private fun actionLabel(status: String) = when (status) {
    "confirmed" -> "✔ Confirm"
    "declined" -> "✖ Decline"
    "completed" -> "🏁 Completed"
    "cancelled" -> "Cancel booking"
    else -> status
}

/** One booking, seen by the traveller or (asSeller) by the partner or owner. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookingCard(viewModel: AppViewModel, booking: Booking, asSeller: Boolean) {
    val state = viewModel.state
    val context = LocalContext.current
    var confirming by remember { mutableStateOf<String?>(null) }
    var reply by rememberSaveable(booking.id) { mutableStateOf("") }

    TosCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${typeEmoji(booking.listingType)} ${booking.listingTitle}", style = MaterialTheme.typography.titleSmall, color = Tos.c.text, modifier = Modifier.weight(1f))
            Tag(booking.status.uppercase(), statusColor(booking.status, Tos.c))
        }
        Note(
            "📅 ${prettyDay(booking.date)}" + (if (booking.endDate.isBlank()) "" else " → ${prettyDay(booking.endDate)}") +
                " · 👥 ${booking.guests}" + (if (booking.units > 1) " · × ${booking.units}" else "") + " · 📍 ${booking.city}",
        )
        Text(totalText(state, booking.total), style = MaterialTheme.typography.titleMedium, color = Tos.c.accent)
        if (booking.tripId.isNotBlank()) Note("Part of trip ${booking.tripId.removePrefix("trip_")}")
        if (asSeller) {
            Body("👤 ${booking.contactName}" + (if (booking.nationality.isBlank()) "" else " · ${booking.nationality}"))
            Note("📞 ${booking.contactPhone}  ${booking.contactEmail}")
        }
        if (booking.pickup.isNotBlank()) Note("🚩 Pickup: ${booking.pickup}")
        if (booking.notes.isNotBlank()) Note("📝 ${booking.notes}")
        if (booking.partnerNote.isNotBlank()) Note("💬 Partner: ${booking.partnerNote}", Tos.c.accent)

        val next = nextStatuses(booking.status, asSeller)
        if (asSeller && next.isNotEmpty()) Field(reply, { reply = it }, "Reply to traveller (optional)")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            next.forEach { status ->
                val risky = status == "declined" || status == "cancelled"
                GhostButton(actionLabel(status), color = if (risky) Tos.c.red else Tos.c.green) {
                    if (risky) confirming = status else viewModel.setBookingStatus(booking.id, status, reply)
                }
            }
            if (asSeller && booking.contactPhone.isNotBlank() && !state.demo) {
                GhostButton("💬 WhatsApp") { context.whatsApp(booking.contactPhone, "Hello ${booking.contactName}, about your Travel OS request for ${booking.listingTitle}.") }
                GhostButton("📞 Call") { context.dial(booking.contactPhone) }
            }
            if (!asSeller && state.settings.whatsapp.isNotBlank()) {
                GhostButton("💬 Ask Travel OS") {
                    context.whatsApp(state.settings.whatsapp, "Hello, I have a question about booking ${booking.id} (${booking.listingTitle}, ${booking.date}).")
                }
            }
        }
        if (!asSeller && booking.status == "confirmed") {
            if (state.settings.paymentLink.isNotBlank()) PrimaryButton("Pay securely") { context.openWeb(state.settings.paymentLink) }
            if (state.settings.upiId.isNotBlank()) Note("UPI: ${state.settings.upiId}")
            Note("Check the final price and cancellation rules in writing before paying.")
        }
    }

    confirming?.let { status ->
        ConfirmDialog(actionLabel(status).removePrefix("✖ ") + "?", booking.listingTitle, "Yes", { confirming = null }) {
            viewModel.setBookingStatus(booking.id, status, reply)
        }
    }
}
