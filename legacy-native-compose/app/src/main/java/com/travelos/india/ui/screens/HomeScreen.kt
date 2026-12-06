// Home, laid out like the website: live clock pill, globe, packages card, "Where to?", destinations, partners.
package com.travelos.india.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.travelos.india.core.partnerLabel
import com.travelos.india.core.typeEmoji
import com.travelos.india.core.unitLabel
import com.travelos.india.data.coverRef
import com.travelos.india.data.photoRef
import com.travelos.india.ui.AppViewModel
import com.travelos.india.ui.Routes
import com.travelos.india.ui.components.Chip
import com.travelos.india.ui.components.Field
import com.travelos.india.ui.components.GhostButton
import com.travelos.india.ui.components.Globe
import com.travelos.india.ui.components.Note
import com.travelos.india.ui.components.Photo
import com.travelos.india.ui.components.PrimaryButton
import com.travelos.india.ui.components.Screen
import com.travelos.india.ui.components.SectionTitle
import com.travelos.india.ui.components.Tag
import com.travelos.india.ui.components.TosCard
import com.travelos.india.ui.theme.Tos
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.delay

private val TOP_PLACES = listOf("agra", "jaipur", "varanasi", "delhi", "manali", "north-goa", "udaipur", "amritsar", "munnar", "kedarnath")
private val QUICK_SEARCH = listOf("Char Dham", "Kedarnath", "Manali", "Jaisalmer", "Kashmir", "Goa", "Darjeeling", "Andaman")

@Composable
private fun StatusPill(mode: String) {
    val time by produceState("") {
        val format = SimpleDateFormat("hh:mm:ss a", Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Kolkata") }
        while (true) {
            value = format.format(Date()).lowercase()
            delay(1000)
        }
    }
    Text(
        "● $time IST · $mode", style = MaterialTheme.typography.labelSmall, color = Tos.c.accent2.takeUnless { Tos.c.light } ?: Tos.c.accent,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier.border(1.dp, Tos.c.accent2.copy(alpha = 0.4f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(viewModel: AppViewModel, go: (String) -> Unit) {
    val state = viewModel.state
    var query by rememberSaveable { mutableStateOf("") }

    Screen {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            StatusPill(if (state.demo) "DEMO" else if (state.offline) "OFFLINE" else "LIVE")
            Spacer(Modifier.weight(1f))
            Chip(if (state.currency == "USD") "$ USD" else "₹ INR") { viewModel.setCurrency(if (state.currency == "USD") "INR" else "USD") }
        }

        Globe(
            listOf(
                "🏨 Stay" to { go(Routes.explore(2)) }, "🍛 Food" to { go(Routes.explore(3)) },
                "🚕 Cab" to { go(Routes.explore(4)) }, "🧑‍🏫 Guides" to { go(Routes.explore(5)) },
                "🧳 Packages" to { go(Routes.explore(1)) }, "🆘 SOS" to { go(Routes.SOS) },
            ),
        )
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Your Travel Saathi 💙", style = MaterialTheme.typography.headlineSmall, color = Tos.c.text)
            Text("ONE PLATFORM. EVERY JOURNEY.", style = MaterialTheme.typography.labelSmall, color = Tos.c.accent, fontFamily = FontFamily.Monospace)
            Text(
                "No one travels alone — a Saathi on every journey. 🤝", style = MaterialTheme.typography.titleSmall, color = Tos.c.text,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
            )
        }

        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(Brush.horizontalGradient(listOf(Tos.c.accent.copy(alpha = 0.18f), Tos.c.saffron.copy(alpha = 0.16f))))
                .horizontalScroll(rememberScrollState()).padding(4.dp),
        ) {
            listOf("🧳 Packages" to 1, "🏨 Stay" to 2, "🍛 Food" to 3, "🚕 Cab" to 4, "🧑‍🏫 Guides" to 5, "🗺️ Places" to 0).forEach { (label, tab) ->
                Text(
                    label, style = MaterialTheme.typography.labelLarge, color = Tos.c.text,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { go(Routes.explore(tab)) }.padding(horizontal = 14.dp, vertical = 11.dp),
                )
            }
        }

        if (state.settings.announcement.isNotBlank()) TosCard(highlight = true) { Text("📣 ${state.settings.announcement}", color = Tos.c.text) }
        if (state.offline) Note("Showing saved information. Check your connection.", Tos.c.saffron)

        TosCard(highlight = true) {
            Text("🧳 Packages — all India", style = MaterialTheme.typography.titleLarge, color = Tos.c.text)
            Note("${state.visiblePlaces.size} places · plans, sample budgets and booking requests")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QUICK_SEARCH.forEach { name -> Chip(name) { go(Routes.explore(0, name)) } }
            }
            PrimaryButton("🧳  See all packages") { go(Routes.explore(1)) }
        }

        TosCard {
            Text("Where to?", style = MaterialTheme.typography.headlineSmall, color = Tos.c.text)
            Note("Place, state or sight — then add stay, cab, food and guide")
            Field(query, { query = it }, "e.g. Jaipur, Taj Mahal, Kerala")
            PrimaryButton("🔎  Search") { go(Routes.explore(0, query.trim())) }
        }

        TosCard(onClick = { go(Routes.GUIDE) }) {
            Text("🌍 Visiting India from abroad?", style = MaterialTheme.typography.titleMedium, color = Tos.c.text)
            Note("Visa, SIM, money, safety and airport pickup — see the arrival guide.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton("📖 Arrival guide") { go(Routes.GUIDE) }
                GhostButton("🚕 Airport pickup") { go(Routes.explore(4, "airport")) }
            }
        }

        SectionTitle("Top destinations", "See all") { go(Routes.explore(0)) }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val byId = state.visiblePlaces.associateBy { it.id }
            TOP_PLACES.mapNotNull { byId[it] }.forEach { place ->
                TosCard(Modifier.width(180.dp), onClick = { go(Routes.place(place.id)) }) {
                    Photo(place.photoRef(), height = 105.dp, radius = 12.dp)
                    Text(place.name, style = MaterialTheme.typography.titleSmall, color = Tos.c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Note("${place.typicalDays} days · ${place.state}")
                }
            }
        }

        if (state.listings.isNotEmpty()) {
            SectionTitle("Book with partners", "See all") { go(Routes.explore(2)) }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                state.listings.distinctBy { it.type }.plus(state.listings).distinctBy { it.id }.take(10).forEach { listing ->
                    TosCard(Modifier.width(220.dp), onClick = { go(Routes.listing(listing.id)) }) {
                        Photo(listing.coverRef(), height = 115.dp, radius = 12.dp)
                        Text("${typeEmoji(listing.type)} ${listing.title}", style = MaterialTheme.typography.titleSmall, color = Tos.c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Note("📍 ${listing.city}")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (listing.price == 0) "Price on request" else "${state.money(listing.price)} ${unitLabel(listing.unit)}",
                                style = MaterialTheme.typography.labelMedium, color = Tos.c.accent, modifier = Modifier.weight(1f),
                            )
                            if (listing.demo) Tag("DEMO", Tos.c.saffron)
                        }
                    }
                }
            }
        }

        TosCard {
            Text("🤝 Join Travel OS", style = MaterialTheme.typography.titleMedium, color = Tos.c.text)
            Note("Own a hotel, restaurant, cab or agency, or work as a guide? List free and get booking requests.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("hotel", "restaurant", "cab", "package", "guide").forEach { type ->
                    GhostButton("${typeEmoji(type)} ${partnerLabel(type)}") {
                        go(if (state.user?.isPartner == true) Routes.editListing(type = type) else if (state.user != null) Routes.PARTNER else Routes.auth(partner = true))
                    }
                }
            }
        }
    }
}
