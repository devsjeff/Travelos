// "Packages" tab: all places, plus partner packages, hotels, food, cabs and guides.
package com.travelos.india.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.travelos.india.core.typeEmoji
import com.travelos.india.core.unitLabel
import com.travelos.india.data.Listing
import com.travelos.india.data.Place
import com.travelos.india.data.coverRef
import com.travelos.india.data.photoRef
import com.travelos.india.ui.AppViewModel
import com.travelos.india.ui.Routes
import com.travelos.india.ui.UiState
import com.travelos.india.ui.components.Chip
import com.travelos.india.ui.components.ChipRow
import com.travelos.india.ui.components.EmptyState
import com.travelos.india.ui.components.Field
import com.travelos.india.ui.components.GhostButton
import com.travelos.india.ui.components.Header
import com.travelos.india.ui.components.Note
import com.travelos.india.ui.components.Photo
import com.travelos.india.ui.components.PrimaryButton
import com.travelos.india.ui.components.Tag
import com.travelos.india.ui.components.TosCard
import com.travelos.india.ui.theme.Tos

private val EXPLORE_TABS = listOf("🗺️ Places", "🧳 Packages", "🏨 Hotels", "🍛 Food", "🚕 Cabs", "🧑‍🏫 Guides")
private val TAB_TYPES = listOf("", "package", "hotel", "restaurant", "cab", "guide")

val PLACE_TYPES: List<Pair<String, String>> = listOf(
    "" to "🌍 All", "hill" to "⛰️ Hills", "snow" to "❄️ Snow", "temple" to "🛕 Temples", "beach" to "🏖️ Beach", "heritage" to "🏰 Heritage",
    "wildlife" to "🐯 Wildlife", "desert" to "🏜️ Desert", "nature" to "🌿 Nature", "adventure" to "🧗 Adventure", "island" to "🏝️ Islands",
    "circuit" to "🧭 Circuits / Yatra", "city" to "🌆 Cities",
)

private fun Place.matches(query: String): Boolean {
    if (query.isBlank()) return true
    val haystack = "$name $state ${highlights.joinToString(" ")}".lowercase()
    return query.lowercase().split(" ").filter { it.isNotBlank() }.all { it in haystack }
}

private fun Listing.matches(query: String): Boolean {
    if (query.isBlank()) return true
    val haystack = "$title $city $state $description ${tags.joinToString(" ")} ${details.values.joinToString(" ")}".lowercase()
    return query.lowercase().split(" ").filter { it.isNotBlank() }.all { it in haystack }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(viewModel: AppViewModel, go: (String) -> Unit, startTab: Int, startQuery: String) {
    val state = viewModel.state
    var tab by rememberSaveable(startTab, startQuery) { mutableIntStateOf(startTab.coerceIn(0, EXPLORE_TABS.lastIndex)) }
    var query by rememberSaveable(startTab, startQuery) { mutableStateOf(startQuery) }
    var type by rememberSaveable { mutableStateOf("") }
    var region by rememberSaveable { mutableStateOf("") }
    var stateMenu by remember { mutableStateOf(false) }

    val places = remember(state.places, query, type, region) {
        state.visiblePlaces.filter { (type.isBlank() || it.type == type) && (region.isBlank() || it.state == region) && it.matches(query) }
    }
    val listings = remember(state.listings, query, tab) { state.listings.filter { it.type == TAB_TYPES[tab] && it.matches(query) } }
    val regions = remember(state.places) { state.visiblePlaces.map { it.state }.distinct().sorted() }

    Column(Modifier.fillMaxSize()) {
        Header("🧳 Packages — all India", subtitle = "Pick a place, or book a partner. Prices shown are what the partner listed.")
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChipRow(EXPLORE_TABS.indices.toList(), tab, { EXPLORE_TABS[it] }) { tab = it; query = "" }
                    Field(query, { query = it }, if (tab == 0) "🔎 Where to? e.g. Manali, Kedarnath" else "🔎 Search city or name")
                    if (tab == 0) {
                        Box {
                            GhostButton((region.ifBlank { "All states / UT" }) + "  ▾", Modifier.fillMaxWidth()) { stateMenu = true }
                            DropdownMenu(stateMenu, { stateMenu = false }) {
                                DropdownMenuItem({ Text("All states / UT") }, { region = ""; stateMenu = false })
                                regions.forEach { name -> DropdownMenuItem({ Text(name) }, { region = name; stateMenu = false }) }
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PLACE_TYPES.forEach { (key, label) -> Chip(label, type == key) { type = key } }
                        }
                        Text("🗺️ Places (${places.size})", style = MaterialTheme.typography.titleMedium, color = Tos.c.text)
                    }
                }
            }
            if (tab == 0) {
                if (places.isEmpty()) item { EmptyState("🔎", "No place matches. Try another word or choose All.") }
                items(places, key = { it.id }) { PlaceCard(it) { go(Routes.place(it.id)) } }
            } else {
                if (listings.isEmpty()) item {
                    EmptyState(typeEmoji(TAB_TYPES[tab]), "No partner here yet. Know one? Invite them to join.", "Join as partner") {
                        go(if (state.user == null) Routes.auth(partner = true) else Routes.PARTNER)
                    }
                }
                items(listings, key = { it.id }) { listing ->
                    ListingCard(state, listing, onOpen = { go(Routes.listing(listing.id)) }, onBook = { go(Routes.book(listing.id)) }, onAdd = { viewModel.addToTrip(listing) })
                }
            }
        }
    }
}

@Composable
private fun PlaceCard(place: Place, onClick: () -> Unit) {
    TosCard(onClick = onClick) {
        Photo(place.photoRef(), height = 140.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(place.name, style = MaterialTheme.typography.titleMedium, color = Tos.c.text)
                Note("📍 ${place.state} · 🗓 ${place.bestMonths} · ⏱ ${place.typicalDays} days")
            }
            GhostButton("➕ Plan", onClick = onClick)
        }
        Text("✨ " + place.highlights.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Tos.c.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ListingCard(state: UiState, listing: Listing, onOpen: () -> Unit, onBook: () -> Unit, onAdd: () -> Unit) {
    TosCard(onClick = onOpen) {
        Photo(listing.coverRef(), height = 150.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(listing.title, style = MaterialTheme.typography.titleMedium, color = Tos.c.text, modifier = Modifier.weight(1f))
            if (listing.demo) Tag("DEMO", Tos.c.saffron) else Tag("✔ Verified", Tos.c.green)
        }
        Note("📍 ${listing.city}${if (listing.state.isBlank() || listing.state == listing.city) "" else ", " + listing.state}")
        if (listing.tags.isNotEmpty()) Note("✔ " + listing.tags.take(3).joinToString("  ✔ "), Tos.c.green)
        Text(
            if (listing.price == 0) "Price on request" else "${state.money(listing.price)} ${unitLabel(listing.unit)}",
            style = MaterialTheme.typography.titleMedium, color = Tos.c.accent,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("Book now", Modifier.weight(1f), onClick = onBook)
            GhostButton("➕ My Trip", Modifier.padding(start = 2.dp), onClick = onAdd)
        }
    }
}
