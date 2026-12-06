// Arrival guide for foreign visitors, and SOS with Indian emergency numbers.
package com.travelos.india.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.travelos.india.data.Contact
import com.travelos.india.ui.AppViewModel
import com.travelos.india.ui.Routes
import com.travelos.india.ui.components.Body
import com.travelos.india.ui.components.Field
import com.travelos.india.ui.components.GhostButton
import com.travelos.india.ui.components.Note
import com.travelos.india.ui.components.PrimaryButton
import com.travelos.india.ui.components.Screen
import com.travelos.india.ui.components.SectionTitle
import com.travelos.india.ui.components.TosCard
import com.travelos.india.ui.components.dial
import com.travelos.india.ui.components.openWeb
import com.travelos.india.ui.components.sms
import com.travelos.india.ui.components.whatsApp
import com.travelos.india.ui.theme.Tos

private val ARRIVAL = listOf(
    "🛂 Before you fly" to listOf(
        "Most visitors need a visa. Apply only on the official Indian e-Visa website and check the current rules, fees and timing there.",
        "Check your passport has enough validity and blank pages for the visa rules.",
        "Buy travel and health insurance, and ask a doctor about vaccines.",
    ),
    "✈️ At the airport" to listOf(
        "Pre-book your pickup so you are not choosing a driver at midnight. Match the car number before getting in.",
        "Use official counters for SIM cards and currency exchange.",
        "A prepaid SIM usually needs your passport, visa and a photo; activation can take a few hours.",
    ),
    "💰 Money" to listOf(
        "The currency is the rupee (₹). Cards work in many hotels and large shops; carry small cash for autos and stalls.",
        "Many monuments have a separate ticket price for foreign visitors.",
        "Tipping is optional. Agree taxi and rickshaw fares before the ride.",
    ),
    "🥤 Health and food" to listOf(
        "Drink sealed or filtered water. Start with freshly cooked, hot food.",
        "Say \"not spicy, please\" if you need to. Carry ORS and your regular medicines with prescriptions.",
    ),
    "🛕 Culture" to listOf(
        "Cover shoulders and knees at religious places and remove shoes. Ask before photographing people.",
        "The Taj Mahal is closed on Fridays.",
    ),
    "🔌 Practical" to listOf(
        "Plugs are types C, D and M at 230 V. US visitors need an adapter, and should check chargers accept 230 V.",
        "India is on IST (UTC +5:30). Traffic drives on the left.",
        "Carry your passport and visa; hotels must record them for foreign guests.",
    ),
)

@Composable
fun ArrivalGuideScreen(go: (String) -> Unit, back: () -> Unit) {
    val context = LocalContext.current
    Screen("🌍 Arrival guide", back, "For visitors from the US and elsewhere. Rules change: check official sources.") {
        ARRIVAL.forEach { (title, points) ->
            TosCard {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Tos.c.text)
                points.forEach { Body("• $it") }
            }
        }
        GhostButton("🔗 Official e-Visa website", Modifier.fillMaxWidth()) { context.openWeb("https://indianvisaonline.gov.in/") }
        PrimaryButton("🚕 Book an airport pickup") { go(Routes.explore(4, "airport")) }
        GhostButton("🆘 Emergency numbers", Modifier.fillMaxWidth(), Tos.c.red) { go(Routes.SOS) }
    }
}

private val HELPLINES = listOf(
    "112" to "National emergency (police, fire, medical)", "108" to "Ambulance", "1363" to "Tourist helpline", "1091" to "Women's helpline",
)

@Composable
fun SosScreen(viewModel: AppViewModel, back: () -> Unit) {
    val state = viewModel.state
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(state.emergency.name) }
    var phone by rememberSaveable { mutableStateOf(state.emergency.phone) }
    val help = "I need help. I am travelling in India and using Travel OS. Please call me now."

    Screen("🆘 SOS & safety", back) {
        HELPLINES.forEach { (number, label) ->
            TosCard(onClick = { context.dial(number) }) {
                Text("📞 $number", style = MaterialTheme.typography.headlineSmall, color = Tos.c.red)
                Note(label)
            }
        }
        SectionTitle("Trusted contact")
        Field(name, { name = it }, "Name")
        Field(phone, { phone = it }, "Phone with country code", keyboard = KeyboardType.Phone)
        GhostButton("Save contact", Modifier.fillMaxWidth()) { viewModel.saveEmergency(Contact(name.trim(), phone.trim())) }
        if (state.emergency.phone.isNotBlank()) {
            PrimaryButton("✉️ Send help message to ${state.emergency.name.ifBlank { "contact" }}") { context.sms(state.emergency.phone, help) }
            GhostButton("💬 WhatsApp the help message", Modifier.fillMaxWidth(), Tos.c.green) { context.whatsApp(state.emergency.phone, help) }
        }
        if (state.settings.phone.isNotBlank()) {
            GhostButton("Call ${state.settings.company}", Modifier.fillMaxWidth()) { context.dial("+" + state.settings.phone.removePrefix("+")) }
        }
        Note("Also save your own country's embassy number from its official website.")
    }
}
