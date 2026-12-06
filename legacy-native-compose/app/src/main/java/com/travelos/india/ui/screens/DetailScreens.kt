// A place (plan, sample budget, partners there) and a partner listing (photos, details, book).
package com.travelos.india.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.travelos.india.core.samplePlan
import com.travelos.india.core.sampleRange
import com.travelos.india.core.typeEmoji
import com.travelos.india.core.typeLabel
import com.travelos.india.core.unitLabel
import com.travelos.india.data.coverRef
import com.travelos.india.data.photoRef
import com.travelos.india.data.weatherFor
import com.travelos.india.ui.AppViewModel
import com.travelos.india.ui.Routes
import com.travelos.india.ui.components.Body
import com.travelos.india.ui.components.Chip
import com.travelos.india.ui.components.EmptyState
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
import com.travelos.india.ui.components.openMap
import com.travelos.india.ui.components.whatsApp
import com.travelos.india.ui.theme.Tos

private val TIER_NAMES = listOf("💸 Budget", "👍 Standard", "👑 Premium")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaceScreen(viewModel: AppViewModel, id: String, go: (String) -> Unit, back: () -> Unit) {
    val state = viewModel.state
    val context = LocalContext.current
    val place = state.places.firstOrNull { it.id == id }
    if (place == null) {
        Screen("Place", back) { EmptyState("📍", "This place is not available.") }
        return
    }
    var tier by rememberSaveable { mutableIntStateOf(1) }
    var people by rememberSaveable { mutableIntStateOf(2) }
    var days by rememberSaveable(id) { mutableIntStateOf(place.typicalDays.coerceIn(1, 30)) }
    val weather by produceState<String?>(null, id) { value = weatherFor(place.name, place.state) }
    val nearby = state.listings.filter { it.city.equals(place.name, true) || place.name.contains(it.city, true) }

    Screen(place.name, back) {
        Photo(place.photoRef(), height = 210.dp, radius = 20.dp)
        Note("📍 ${place.state} · 🗓 Best: ${place.bestMonths} · ⏱ ${place.typicalDays} days")
        weather?.let { Note("🌤 Now: $it", Tos.c.accent) }
        TosCard {
            Text("✨ Highlights", style = MaterialTheme.typography.titleMedium, color = Tos.c.text)
            place.highlights.forEach { Body("• $it") }
            if (place.note.isNotBlank()) Note("ℹ️ ${place.note}", Tos.c.saffron)
        }

        TosCard(highlight = true) {
            Text("🧮 Sample budget", style = MaterialTheme.typography.titleMedium, color = Tos.c.text)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TIER_NAMES.forEachIndexed { index, name -> Chip(name, tier == index) { tier = index } }
            }
            Stepper("👥 People", people, 1, 30) { people = it }
            Stepper("📅 Days", days, 1, 30) { days = it }
            val (low, high) = sampleRange(place.type, tier, days, people)
            Text("${state.money(low)} – ${state.money(high)}", style = MaterialTheme.typography.headlineSmall, color = Tos.c.accent)
            Note("SAMPLE estimate for stay, food and local travel. Flights, trains, tickets and permits are extra. The partner confirms the real price.")
        }

        TosCard {
            Text("🗓 Suggested plan", style = MaterialTheme.typography.titleMedium, color = Tos.c.text)
            samplePlan(place.highlights, days).forEach { Body(it) }
        }
        GhostButton("🗺️ Open in Maps", Modifier.fillMaxWidth()) { context.openMap("${place.name}, ${place.state}, India") }

        SectionTitle("Book in ${place.name}")
        if (nearby.isEmpty()) {
            EmptyState("🤝", "No partner has joined in ${place.name} yet.", "Search all partners") { go(Routes.explore(2)) }
        } else {
            nearby.forEach { listing ->
                ListingCard(state, listing, onOpen = { go(Routes.listing(listing.id)) }, onBook = { go(Routes.book(listing.id)) }, onAdd = { viewModel.addToTrip(listing) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListingScreen(viewModel: AppViewModel, id: String, go: (String) -> Unit, back: () -> Unit) {
    val state = viewModel.state
    val context = LocalContext.current
    val listing = state.listing(id)
    if (listing == null) {
        Screen("Listing", back) { EmptyState("📭", "This listing is not available any more.") }
        return
    }
    val photos = listing.photos.ifEmpty { listOf(listing.coverRef()) }
    val pager = rememberPagerState { photos.size }

    Screen("${typeEmoji(listing.type)} ${typeLabel(listing.type)}", back) {
        HorizontalPager(pager, pageSpacing = 8.dp) { page -> Photo(photos[page], height = 220.dp, radius = 20.dp) }
        if (photos.size > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            repeat(photos.size) { Box(Modifier.size(7.dp).clip(CircleShape).background(if (it == pager.currentPage) Tos.c.accent else Tos.c.line)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(listing.title, style = MaterialTheme.typography.headlineSmall, color = Tos.c.text, modifier = Modifier.weight(1f))
            if (listing.demo) Tag("DEMO", Tos.c.saffron) else Tag("✔ Verified", Tos.c.green)
        }
        Note("📍 ${listing.city}${if (listing.state.isBlank()) "" else ", " + listing.state}")
        Text(
            if (listing.price == 0) "Price on request" else "${state.money(listing.price)} ${unitLabel(listing.unit)}",
            style = MaterialTheme.typography.titleLarge, color = Tos.c.accent,
        )
        if (listing.tags.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listing.tags.forEach { Tag(it, Tos.c.green) }
        }
        if (listing.description.isNotBlank()) TosCard { Body(listing.description) }
        if (listing.details.isNotEmpty()) TosCard {
            listing.details.forEach { (name, value) ->
                Note(name)
                Body(value)
            }
        }
        PrimaryButton("Book now", Modifier.fillMaxWidth().padding(top = 4.dp)) { go(Routes.book(listing.id)) }
        GhostButton("➕ Add to My Trip", Modifier.fillMaxWidth()) { viewModel.addToTrip(listing) }
        GhostButton("🗺️ Open in Maps", Modifier.fillMaxWidth()) { context.openMap("${listing.title}, ${listing.city}, India") }
        if (!listing.demo && listing.phone.isNotBlank()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton("💬 WhatsApp", Modifier.weight(1f), Tos.c.green) {
                context.whatsApp(listing.phone, "Hello, I found ${listing.title} on Travel OS India and have a question.")
            }
            GhostButton("📞 Call", Modifier.weight(1f)) { context.dial(listing.phone) }
        }
        Note(
            if (listing.demo) "This is a sample listing for trying the app. It is not a real business."
            else "Nothing is booked until the partner confirms. Pay only after you get the price and cancellation rules in writing.",
        )
    }
}
