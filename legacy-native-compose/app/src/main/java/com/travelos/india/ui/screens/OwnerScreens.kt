// Owner panel: check partners, edit places, see bookings, change settings, read the change log.
package com.travelos.india.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.travelos.india.core.typeEmoji
import com.travelos.india.core.unitLabel
import com.travelos.india.data.Listing
import com.travelos.india.data.Place
import com.travelos.india.data.coverRef
import com.travelos.india.data.photoRef
import com.travelos.india.ui.AppViewModel
import com.travelos.india.ui.Routes
import com.travelos.india.ui.components.Chip
import com.travelos.india.ui.components.ChipRow
import com.travelos.india.ui.components.ConfirmDialog
import com.travelos.india.ui.components.EmptyState
import com.travelos.india.ui.components.Field
import com.travelos.india.ui.components.GhostButton
import com.travelos.india.ui.components.Note
import com.travelos.india.ui.components.Photo
import com.travelos.india.ui.components.PrimaryButton
import com.travelos.india.ui.components.Screen
import com.travelos.india.ui.components.Stepper
import com.travelos.india.ui.components.Tag
import com.travelos.india.ui.components.TosCard
import com.travelos.india.ui.components.dial
import com.travelos.india.ui.theme.Tos
import androidx.compose.ui.platform.LocalContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val OWNER_TABS = listOf("✅ Partners", "🗺️ Places", "📒 Bookings", "⚙️ Settings", "🕘 Log")

@Composable
fun OwnerScreen(viewModel: AppViewModel, go: (String) -> Unit, back: () -> Unit) {
    val state = viewModel.state
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Screen("🛡️ Owner panel", back) {
        if (state.user?.isOwner != true) {
            EmptyState("🔒", "Only the platform owner can open this.")
            return@Screen
        }
        ChipRow(OWNER_TABS.indices.toList(), tab, { OWNER_TABS[it] }) { tab = it }
        GhostButton("🔄 Refresh", Modifier.fillMaxWidth()) { viewModel.refresh() }
        when (tab) {
            0 -> Partners(viewModel, go)
            1 -> Places(viewModel, go)
            2 -> {
                if (state.allBookings.isEmpty()) EmptyState("📒", "No bookings yet.")
                state.allBookings.forEach { BookingCard(viewModel, it, asSeller = true) }
            }
            3 -> Settings(viewModel)
            else -> {
                if (state.log.isEmpty()) EmptyState("🕘", "No changes yet.")
                val format = remember { SimpleDateFormat("d MMM, HH:mm", Locale.US) }
                state.log.forEach { entry ->
                    TosCard {
                        Text("${entry.who} · ${entry.action} ${entry.entity}", style = MaterialTheme.typography.titleSmall, color = Tos.c.text)
                        Note("${entry.summary}\n${format.format(Date(entry.at))}")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Partners(viewModel: AppViewModel, go: (String) -> Unit) {
    val state = viewModel.state
    val context = LocalContext.current
    var pendingOnly by rememberSaveable { mutableStateOf(true) }
    val list = state.adminListings.filter { !pendingOnly || it.status == "pending" }
    val waiting = state.adminListings.count { it.status == "pending" }

    ChipRow(listOf(true, false), pendingOnly, { if (it) "Waiting ($waiting)" else "All (${state.adminListings.size})" }) { pendingOnly = it }
    if (list.isEmpty()) EmptyState("✅", "Nothing is waiting to be checked.")
    list.forEach { listing -> AdminCard(viewModel, listing, go) { context.dial(listing.phone) } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminCard(viewModel: AppViewModel, listing: Listing, go: (String) -> Unit, call: () -> Unit) {
    val state = viewModel.state
    var note by rememberSaveable(listing.id) { mutableStateOf(listing.reviewNote) }
    TosCard {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Photo(listing.coverRef(), Modifier.width(86.dp), height = 70.dp, radius = 12.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("${typeEmoji(listing.type)} ${listing.title}", style = MaterialTheme.typography.titleSmall, color = Tos.c.text)
                Note("📍 ${listing.city} · " + if (listing.price == 0) "On request" else "${state.money(listing.price)} ${unitLabel(listing.unit)}")
                Tag(listingStatus(listing), if (listing.isPublic) Tos.c.green else Tos.c.saffron)
            }
        }
        Note("📞 ${listing.phone}\n${listing.description}")
        Note("Before approving: call them, check ID and licence, and confirm the price.", Tos.c.saffron)
        Field(note, { note = it.take(300) }, "Note to partner (optional)")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (listing.status != "approved") GhostButton("✔ Approve", color = Tos.c.green) { viewModel.reviewListing(listing.id, "approved", note) }
            if (listing.status != "rejected") GhostButton("✖ Reject", color = Tos.c.red) { viewModel.reviewListing(listing.id, "rejected", note) }
            if (listing.status == "approved") GhostButton("🙈 Hide", color = Tos.c.saffron) { viewModel.reviewListing(listing.id, "hidden", note) }
            GhostButton("✏️ Edit") { go(Routes.editListing(listing.id, listing.type)) }
            if (!listing.demo) GhostButton("📞 Call", onClick = call)
        }
    }
}

@Composable
private fun Places(viewModel: AppViewModel, go: (String) -> Unit) {
    val state = viewModel.state
    var query by rememberSaveable { mutableStateOf("") }
    val found = state.places.filter { query.isBlank() || it.name.contains(query, true) || it.state.contains(query, true) }

    PrimaryButton("➕ Add a place") { go(Routes.editPlace()) }
    Field(query, { query = it }, "Search ${state.places.size} places")
    found.take(25).forEach { place ->
        TosCard(onClick = { go(Routes.editPlace(place.id)) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Photo(place.photoRef(), Modifier.width(76.dp), height = 58.dp, radius = 10.dp)
                Column(Modifier.weight(1f)) {
                    Text(place.name, style = MaterialTheme.typography.titleSmall, color = Tos.c.text)
                    Note(place.state)
                    if (place.hidden) Tag("HIDDEN", Tos.c.red)
                }
                Text("✏️", color = Tos.c.text)
            }
        }
    }
    if (found.size > 25) Note("Showing 25 of ${found.size}. Search to narrow down.")
}

@Composable
private fun Settings(viewModel: AppViewModel) {
    val saved = viewModel.state.settings
    var form by remember(saved) { mutableStateOf(saved) }
    Field(form.company, { form = form.copy(company = it) }, "Company name")
    Field(form.whatsapp, { form = form.copy(whatsapp = it) }, "WhatsApp number with country code", keyboard = KeyboardType.Phone)
    Field(form.phone, { form = form.copy(phone = it) }, "Phone number with country code", keyboard = KeyboardType.Phone)
    Field(form.usdRate, { form = form.copy(usdRate = it) }, "₹ per 1 US dollar (for estimates)", keyboard = KeyboardType.Decimal)
    Field(form.announcement, { form = form.copy(announcement = it) }, "Announcement on Home (empty = none)", singleLine = false)
    Field(form.paymentLink, { form = form.copy(paymentLink = it.trim()) }, "Razorpay payment link (optional)")
    Field(form.upiId, { form = form.copy(upiId = it.trim()) }, "UPI ID (optional)")
    Note("Travellers see these. Never put a secret key or password here.", Tos.c.saffron)
    PrimaryButton("Save settings", enabled = viewModel.state.busy == 0) { viewModel.saveSettings(form) }
}

private fun slug(name: String) = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(50)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditPlaceScreen(viewModel: AppViewModel, id: String, back: () -> Unit) {
    val state = viewModel.state
    val isNew = id == "new"
    val old = state.places.firstOrNull { it.id == id }
    if (state.user?.isOwner != true || (!isNew && old == null)) {
        Screen("Place", back) { EmptyState("🔒", "Not available.") }
        return
    }
    val start = old ?: Place()
    var name by rememberSaveable(id) { mutableStateOf(start.name) }
    var region by rememberSaveable(id) { mutableStateOf(start.state) }
    var type by rememberSaveable(id) { mutableStateOf(start.type) }
    var months by rememberSaveable(id) { mutableStateOf(start.bestMonths) }
    var days by rememberSaveable(id) { mutableIntStateOf(start.typicalDays) }
    var highlights by rememberSaveable(id) { mutableStateOf(start.highlights.joinToString("\n")) }
    var note by rememberSaveable(id) { mutableStateOf(start.note) }
    var photo by rememberSaveable(id) { mutableStateOf(start.photo) }
    var hidden by rememberSaveable(id) { mutableStateOf(start.hidden) }
    var samples by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.uploadPhoto(uri) { photo = it }
    }

    Screen(if (isNew) "Add place" else "Edit place", back) {
        Photo(start.copy(type = type, photo = photo).photoRef(), height = 170.dp)
        GhostButton("📷 Upload photo", Modifier.fillMaxWidth()) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        GhostButton("🖼️ Use a sample picture", Modifier.fillMaxWidth()) { samples = true }
        if (photo.isNotBlank()) GhostButton("✕ Remove my photo", Modifier.fillMaxWidth(), Tos.c.red) { photo = "" }
        Field(name, { name = it.take(60) }, "Place name")
        Field(region, { region = it.take(60) }, "State")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PLACE_TYPES.drop(1).forEach { (key, label) -> Chip(label, type == key) { type = key } }
        }
        Field(months, { months = it.take(60) }, "Best months", placeholder = "Oct–Mar")
        Stepper("Typical days", days, 1, 30) { days = it }
        Field(highlights, { highlights = it }, "Highlights (one per line)", singleLine = false)
        Field(note, { note = it.take(500) }, "Note: permits, closures, how to reach", singleLine = false)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Hide from travellers", style = MaterialTheme.typography.titleSmall, color = Tos.c.text, modifier = Modifier.weight(1f))
            Switch(hidden, { hidden = it })
        }
        PrimaryButton("Save place", enabled = state.busy == 0) {
            if (name.trim().length < 2 || region.trim().length < 2) return@PrimaryButton viewModel.say("Enter the place name and state")
            var newId = if (isNew) slug(name).ifBlank { "place" } else id
            if (isNew) while (state.places.any { it.id == newId }) newId += "-2"
            val list = highlights.split("\n").map { it.trim().take(80) }.filter { it.isNotEmpty() }.take(8)
            viewModel.savePlace(Place(newId, name.trim(), region.trim(), type, months.trim(), days, list, note.trim(), photo, hidden), back)
        }
        if (!isNew) GhostButton("Delete / undo my changes", Modifier.fillMaxWidth(), Tos.c.red) { removing = true }
        Note("Built-in places can be hidden or edited. \"Undo\" brings back the original text; places you added are deleted.")
    }

    if (samples) SamplePhotoDialog({ samples = false }) { photo = it }
    if (removing) ConfirmDialog("Remove your changes?", "$name: your edit is removed. A place you added is deleted.", "Remove", { removing = false }) {
        viewModel.deletePlace(id, back)
    }
}
