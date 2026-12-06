// Partner side: my listings, booking requests, and the add / edit form with photos.
package com.travelos.india.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.travelos.india.core.LISTING_TYPES
import com.travelos.india.core.partnerLabel
import com.travelos.india.core.typeEmoji
import com.travelos.india.core.unitLabel
import com.travelos.india.core.unitsFor
import com.travelos.india.core.validateListing
import com.travelos.india.data.AppJson
import com.travelos.india.data.Listing
import com.travelos.india.data.SAMPLE_PHOTOS
import com.travelos.india.data.coverRef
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
import com.travelos.india.ui.components.SectionTitle
import com.travelos.india.ui.components.Tag
import com.travelos.india.ui.components.TosCard
import com.travelos.india.ui.theme.Tos
import kotlinx.serialization.encodeToString

fun listingStatus(listing: Listing): String = when {
    listing.status == "pending" -> "WAITING FOR CHECK"
    listing.status == "rejected" -> "REJECTED"
    listing.status == "hidden" -> "HIDDEN BY OWNER"
    !listing.active -> "PAUSED"
    else -> "LIVE"
}

@Composable
private fun statusColor(listing: Listing) = when (listingStatus(listing)) {
    "LIVE" -> Tos.c.green
    "REJECTED", "HIDDEN BY OWNER" -> Tos.c.red
    else -> Tos.c.saffron
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PartnerScreen(viewModel: AppViewModel, go: (String) -> Unit, back: () -> Unit) {
    val state = viewModel.state
    val user = state.user
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var deleting by remember { mutableStateOf<Listing?>(null) }

    Screen("💼 My business", back) {
        if (user == null) {
            EmptyState("🔐", "Create a partner account to list your business.", "Create account") { go(Routes.auth(partner = true)) }
            return@Screen
        }
        if (!user.isPartner) {
            var phone by rememberSaveable { mutableStateOf(user.phone) }
            TosCard {
                Text("🤝 Become a partner", style = MaterialTheme.typography.titleMedium, color = Tos.c.text)
                Note("Add your hotel, restaurant, cab, agency or guide service. The owner checks each listing before travellers see it.")
                Field(phone, { phone = it }, "Business phone", keyboard = KeyboardType.Phone)
                PrimaryButton("Become a partner") { viewModel.becomePartner(phone.trim()) {} }
            }
            return@Screen
        }

        val waiting = state.partnerBookings.count { it.status == "requested" }
        ChipRow(listOf(0, 1), tab, { if (it == 0) "📋 My listings (${state.myListings.size})" else "🔔 Requests ($waiting new)" }) { tab = it }
        GhostButton("🔄 Refresh", Modifier.fillMaxWidth()) { viewModel.refresh() }

        if (tab == 1) {
            if (state.partnerBookings.isEmpty()) EmptyState("🔔", "No booking requests yet.")
            state.partnerBookings.forEach { BookingCard(viewModel, it, asSeller = true) }
            return@Screen
        }

        SectionTitle("Add new")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LISTING_TYPES.forEach { type -> GhostButton("➕ ${typeEmoji(type)} ${partnerLabel(type)}") { go(Routes.editListing(type = type)) } }
        }
        if (state.myListings.isEmpty()) EmptyState("📋", "You have no listings yet. Add your first one above.")
        state.myListings.forEach { listing ->
            TosCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Photo(listing.coverRef(), Modifier.width(86.dp), height = 70.dp, radius = 12.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(listing.title, style = MaterialTheme.typography.titleSmall, color = Tos.c.text)
                        Note("${typeEmoji(listing.type)} ${listing.city} · " + if (listing.price == 0) "On request" else "${state.money(listing.price)} ${unitLabel(listing.unit)}")
                        Tag(listingStatus(listing), statusColor(listing))
                    }
                }
                if (listing.reviewNote.isNotBlank() && listing.status != "approved") Note("Owner: ${listing.reviewNote}", Tos.c.saffron)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton("✏️ Edit") { go(Routes.editListing(listing.id, listing.type)) }
                    GhostButton(if (listing.active) "⏸ Pause" else "▶ Resume") { viewModel.saveListing(listing.copy(active = !listing.active)) {} }
                    GhostButton("🗑 Delete", color = Tos.c.red) { deleting = listing }
                }
            }
        }
    }

    deleting?.let { listing ->
        ConfirmDialog("Delete listing?", "${listing.title} will be removed. Past bookings stay.", "Delete", { deleting = null }) {
            viewModel.deleteListing(listing.id)
        }
    }
}

private val ListingSaver = Saver<Listing, String>(save = { AppJson.encodeToString(it) }, restore = { AppJson.decodeFromString<Listing>(it) })

private fun tagChoices(type: String) = when (type) {
    "hotel" -> listOf("WiFi", "AC", "Parking", "Veg food", "Foreigners welcome", "English speaking", "Budget", "Family rooms")
    "restaurant" -> listOf("Pure veg", "Veg options", "Family seating", "English menu", "Filtered water", "Mild spice on request")
    "cab" -> listOf("Airport pickup", "Outstation", "Local", "AC", "24x7", "English speaking", "Women driver")
    "guide" -> listOf("English speaking", "Licensed guide", "Photography help", "Small groups", "Seniors friendly")
    else -> listOf("Foreigners welcome", "Families", "Couples", "Seniors friendly", "Airport pickup", "Breakfast", "Veg meals")
}

private fun detailFields(type: String): List<Pair<String, Boolean>> = when (type) {
    "hotel" -> listOf("Rooms" to false, "Facilities" to false, "Check-in / out" to false)
    "restaurant" -> listOf("Cuisine" to false, "Opening hours" to false, "Food" to false, "Must try" to false)
    "cab" -> listOf("Vehicle" to false, "Seats" to false, "Service area" to false)
    "guide" -> listOf("Languages" to false, "Speciality" to false, "Experience" to false)
    else -> listOf("Duration" to false, "Includes" to true, "Excludes" to true, "Day by day" to true, "Cancellation" to true)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditListingScreen(viewModel: AppViewModel, id: String, startType: String, back: () -> Unit) {
    val state = viewModel.state
    val isNew = id == "new"
    val existing = if (isNew) null else (state.myListings + state.adminListings).firstOrNull { it.id == id }
    if (!isNew && existing == null) {
        Screen("Edit listing", back) { EmptyState("⏳", "Loading, or this listing no longer exists.") }
        return
    }
    val type0 = startType.takeIf { it in LISTING_TYPES } ?: "hotel"
    var draft by rememberSaveable(id, stateSaver = ListingSaver) {
        mutableStateOf(existing ?: Listing(type = type0, unit = unitsFor(type0).first(), phone = state.user?.phone.orEmpty()))
    }
    var customTag by rememberSaveable { mutableStateOf("") }
    var samples by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.uploadPhoto(uri) { url -> if (draft.photos.size < 8) draft = draft.copy(photos = draft.photos + url) }
    }

    fun setDetail(key: String, value: String) {
        draft = draft.copy(details = if (value.isEmpty()) draft.details - key else draft.details + (key to value))
    }

    Screen(if (isNew) "Add listing" else "Edit listing", back) {
        if (isNew) ChipRow(LISTING_TYPES, draft.type, { "${typeEmoji(it)} ${partnerLabel(it)}" }) {
            draft = draft.copy(type = it, unit = unitsFor(it).first(), details = emptyMap(), tags = emptyList())
        }
        Field(draft.title, { draft = draft.copy(title = it.take(80)) }, "Name travellers will see")
        Field(draft.city, { draft = draft.copy(city = it) }, "City")
        Field(draft.state, { draft = draft.copy(state = it) }, "State")
        Field(draft.description, { draft = draft.copy(description = it.take(1500)) }, "Short honest description", singleLine = false)
        Field(
            if (draft.price == 0) "" else draft.price.toString(),
            { text -> draft = draft.copy(price = text.filter { it.isDigit() }.take(7).toIntOrNull() ?: 0) },
            "Price in ₹ (empty = on request)", keyboard = KeyboardType.Number,
        )
        ChipRow(unitsFor(draft.type), draft.unit, { unitLabel(it) }) { draft = draft.copy(unit = it) }
        Field(draft.phone, { draft = draft.copy(phone = it) }, "Business phone shown to travellers", keyboard = KeyboardType.Phone)

        SectionTitle("Details")
        detailFields(draft.type).forEach { (key, long) -> Field(draft.details[key].orEmpty(), { setDetail(key, it) }, key, singleLine = !long) }

        SectionTitle("Good to know")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (tagChoices(draft.type) + draft.tags).distinct().forEach { tag ->
                Chip(tag, tag in draft.tags) {
                    draft = draft.copy(tags = if (tag in draft.tags) draft.tags - tag else (draft.tags + tag).take(10))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(customTag, { customTag = it.take(30) }, "Add your own", Modifier.weight(1f))
            GhostButton("Add") {
                val tag = customTag.trim()
                if (tag.isNotEmpty() && tag !in draft.tags && draft.tags.size < 10) draft = draft.copy(tags = draft.tags + tag)
                customTag = ""
            }
        }

        SectionTitle("Photos (${draft.photos.size}/8)")
        Note("The first photo is the cover. Use only photos you own.")
        draft.photos.forEachIndexed { index, ref ->
            TosCard {
                Photo(ref, height = 140.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (index == 0) Tag("COVER") else GhostButton("★ Make cover") { draft = draft.copy(photos = listOf(ref) + (draft.photos - ref)) }
                    GhostButton("✕ Remove", color = Tos.c.red) { draft = draft.copy(photos = draft.photos - ref) }
                }
            }
        }
        if (draft.photos.size < 8) {
            GhostButton("📷 Add photo from gallery", Modifier.fillMaxWidth()) {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            GhostButton("🖼️ Use a sample picture", Modifier.fillMaxWidth()) { samples = true }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Taking bookings", style = MaterialTheme.typography.titleSmall, color = Tos.c.text)
                Note("Switch off to pause without deleting")
            }
            Switch(draft.active, { draft = draft.copy(active = it) })
        }
        if (!isNew && state.user?.isOwner != true) Note("Price and pause changes go live at once. Other changes are checked again by the owner.", Tos.c.saffron)

        PrimaryButton(if (isNew) "Save and send for check" else "Save changes", enabled = state.busy == 0) {
            val clean = draft.copy(title = draft.title.trim(), city = draft.city.trim(), state = draft.state.trim(), phone = draft.phone.trim(), description = draft.description.trim())
            val problem = validateListing(clean)
            if (problem != null) viewModel.say(problem) else viewModel.saveListing(clean, back)
        }
    }

    if (samples) SamplePhotoDialog({ samples = false }) { ref -> draft = draft.copy(photos = (draft.photos + ref).distinct().take(8)) }
}

@Composable
fun SamplePhotoDialog(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sample pictures") },
        text = {
            LazyVerticalGrid(GridCells.Fixed(2), Modifier.height(380.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SAMPLE_PHOTOS) { name ->
                    Photo("asset:$name.jpg", Modifier.fillMaxWidth().clickable { onPick("asset:$name.jpg"); onDismiss() }, height = 84.dp, radius = 10.dp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
