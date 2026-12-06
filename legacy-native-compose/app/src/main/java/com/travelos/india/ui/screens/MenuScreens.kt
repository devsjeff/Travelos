// Menu (account, partner and owner entry, preferences) and sign-in / sign-up.
package com.travelos.india.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.travelos.india.core.validateRegistration
import com.travelos.india.data.RegisterRequest
import com.travelos.india.ui.AppViewModel
import com.travelos.india.ui.Routes
import com.travelos.india.ui.components.Avatar
import com.travelos.india.ui.components.Chip
import com.travelos.india.ui.components.ChipRow
import com.travelos.india.ui.components.ConfirmDialog
import com.travelos.india.ui.components.Field
import com.travelos.india.ui.components.GhostButton
import com.travelos.india.ui.components.Note
import com.travelos.india.ui.components.PrimaryButton
import com.travelos.india.ui.components.Screen
import com.travelos.india.ui.components.SectionTitle
import com.travelos.india.ui.components.Tag
import com.travelos.india.ui.components.TosCard
import com.travelos.india.ui.components.dial
import com.travelos.india.ui.components.whatsApp
import com.travelos.india.ui.theme.ACCENTS
import com.travelos.india.ui.theme.Tos

@Composable
private fun MenuRow(icon: String, title: String, note: String, onClick: () -> Unit) {
    TosCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(icon, style = MaterialTheme.typography.headlineSmall, color = Tos.c.text)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = Tos.c.text)
                Note(note)
            }
            Text("›", style = MaterialTheme.typography.headlineSmall, color = Tos.c.muted)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MenuScreen(viewModel: AppViewModel, go: (String) -> Unit) {
    val state = viewModel.state
    val context = LocalContext.current
    val user = state.user
    var askCode by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }
    var askReset by remember { mutableStateOf(false) }

    Screen("☰ Menu") {
        TosCard {
            if (user == null) {
                Text("Welcome, traveller 👋", style = MaterialTheme.typography.titleMedium, color = Tos.c.text)
                Note("Sign in to book, or to list your business.")
                PrimaryButton("Sign in or create account") { go(Routes.auth()) }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Avatar(user.name)
                    Column {
                        Text(user.name, style = MaterialTheme.typography.titleMedium, color = Tos.c.text)
                        Note(user.email)
                        Tag(user.role.uppercase())
                    }
                }
            }
        }

        MenuRow(
            "💼", if (user?.isPartner == true) "My business" else "Join as a partner",
            if (user?.isPartner == true) "Listings, photos, prices and booking requests" else "Hotel, restaurant, cab, agency or guide — list free",
        ) { go(if (user == null) Routes.auth(partner = true) else Routes.PARTNER) }
        if (user?.isOwner == true) MenuRow("🛡️", "Owner panel", "Approve partners, edit places, settings, change log") { go(Routes.OWNER) }
        else if (user != null && !state.demo) MenuRow("🔑", "Owner access", "For the platform owner only") { askCode = true }
        MenuRow("🌍", "Arrival guide", "For visitors from the US and other countries") { go(Routes.GUIDE) }
        MenuRow("🆘", "SOS & safety", "Emergency numbers and your trusted contact") { go(Routes.SOS) }

        SectionTitle("Money")
        ChipRow(listOf("INR", "USD"), state.currency, { if (it == "INR") "₹ Rupees" else "$ US dollars (estimate)" }) { viewModel.setCurrency(it) }
        if (state.currency == "USD") Note("Estimate at ₹${state.settings.usdRate} per US dollar. You are charged in rupees.")

        SectionTitle("Appearance")
        ChipRow(listOf(false, true), state.light, { if (it) "☀️ Blue & White" else "🌌 Dark space" }) { viewModel.setLight(it) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ACCENTS.forEach { (key, value) -> Chip(value.first, state.accent == key) { viewModel.setAccent(key) } }
        }

        if (state.settings.whatsapp.isNotBlank() || state.settings.phone.isNotBlank()) {
            SectionTitle("Contact ${state.settings.company}")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.settings.whatsapp.isNotBlank()) GhostButton("💬 WhatsApp", Modifier.weight(1f), Tos.c.green) {
                    context.whatsApp(state.settings.whatsapp, "Hello ${state.settings.company}, I need help with a trip.")
                }
                if (state.settings.phone.isNotBlank()) GhostButton("📞 Call", Modifier.weight(1f)) { context.dial("+" + state.settings.phone.removePrefix("+")) }
            }
        }

        if (state.demo) TosCard(highlight = true) {
            Text("🧪 Demo mode", style = MaterialTheme.typography.titleSmall, color = Tos.c.saffron)
            Note("Everything is saved only on this phone and listings are samples. To go live, deploy the backend folder to Cloudflare and set API_BASE_URL in the .env file.")
            GhostButton("Reset demo data", Modifier, Tos.c.saffron) { askReset = true }
        }

        if (user != null) {
            GhostButton("Sign out", Modifier) { viewModel.signOut() }
            GhostButton("Delete account", Modifier, Tos.c.red) { askDelete = true }
        }
        Note("Travel OS India 2.0 · Home to Destination")
    }

    if (askCode) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { askCode = false }, title = { Text("Owner code") },
            text = { Field(code, { code = it }, "Code set on your server", password = true) },
            confirmButton = { TextButton(onClick = { askCode = false; viewModel.claimOwner(code.trim()) { go(Routes.OWNER) } }) { Text("Unlock") } },
            dismissButton = { TextButton(onClick = { askCode = false }) { Text("Cancel") } },
        )
    }
    if (askDelete) ConfirmDialog(
        "Delete account?", "Your account and listings are removed and open bookings are cancelled. This cannot be undone.", "Delete",
        { askDelete = false },
    ) { viewModel.deleteAccount {} }
    if (askReset) ConfirmDialog("Reset demo data?", "All demo accounts, listings and bookings go back to the samples.", "Reset", { askReset = false }) {
        viewModel.resetDemo()
    }
}

@Composable
fun AuthScreen(viewModel: AppViewModel, startAsPartner: Boolean, back: () -> Unit) {
    val state = viewModel.state
    var signUp by rememberSaveable { mutableStateOf(startAsPartner) }
    var role by rememberSaveable { mutableStateOf(if (startAsPartner) "partner" else "traveller") }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var country by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Screen(if (signUp) "Create account" else "Sign in", back) {
        ChipRow(listOf(false, true), signUp, { if (it) "Create account" else "Sign in" }) { signUp = it }
        if (signUp) {
            ChipRow(listOf("traveller", "partner"), role, { if (it == "partner") "💼 I am a partner" else "🧳 I am travelling" }) { role = it }
            Field(name, { name = it }, "Your name")
        }
        Field(email, { email = it }, "Email", keyboard = KeyboardType.Email)
        if (signUp) {
            Field(phone, { phone = it }, if (role == "partner") "Phone (required)" else "Phone (optional)", keyboard = KeyboardType.Phone)
            Field(country, { country = it }, "Country")
        }
        Field(password, { password = it }, if (signUp) "Password (8+ characters)" else "Password", password = true)
        PrimaryButton(if (signUp) "Create account" else "Sign in", enabled = state.busy == 0) {
            if (signUp) {
                val request = RegisterRequest(email.trim(), password, name.trim(), phone.trim(), country.trim(), role)
                val problem = validateRegistration(request)
                if (problem != null) viewModel.say(problem) else viewModel.register(request, back)
            } else if (email.isBlank() || password.isBlank()) {
                viewModel.say("Enter your email and password")
            } else {
                viewModel.signIn(email.trim(), password, back)
            }
        }
        if (state.demo) TosCard(highlight = true) {
            Text("🧪 Try it in one tap (demo)", style = MaterialTheme.typography.titleSmall, color = Tos.c.saffron)
            GhostButton("🧳 Demo traveller (from the US)", Modifier) { viewModel.demoSignIn("traveller", back) }
            GhostButton("💼 Demo partner", Modifier) { viewModel.demoSignIn("partner", back) }
            GhostButton("🛡️ Demo owner", Modifier) { viewModel.demoSignIn("owner", back) }
        }
        Note("By continuing you agree to share the details you enter with the partners you book. We never ask for card numbers, OTPs or passport scans here.")
    }
}
