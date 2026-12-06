// Built-in Travel Saathi answers ("Guide mode") used when live AI is not switched on. Works offline.
package com.travelos.india.data

import com.travelos.india.core.inr
import com.travelos.india.core.samplePerDay

object SaathiGuide {
    val chips = listOf(
        "🙏 Namaste!", "🛂 I am visiting from the US", "🚕 Airport pickup", "🏨 Where to stay?", "🍛 What is safe to eat?",
        "⛰️ Suggest a hill trip", "🛕 Temple etiquette", "💰 Money and tipping", "📖 How do I book?", "🆘 Emergency numbers",
    )

    private val typeWords = mapOf(
        "hill" to "hill", "mountain" to "hill", "snow" to "snow", "temple" to "temple", "yatra" to "circuit", "beach" to "beach",
        "fort" to "heritage", "heritage" to "heritage", "history" to "heritage", "wildlife" to "wildlife", "safari" to "wildlife",
        "desert" to "desert", "adventure" to "adventure", "island" to "island", "nature" to "nature",
    )

    fun answer(question: String, places: List<Place>): String {
        val q = question.lowercase()
        fun has(vararg words: String) = words.any { Regex("\\b" + Regex.escape(it)).containsMatchIn(q) }

        if (has("emergency", "sos", "police", "ambulance", "lost", "help me"))
            return "🆘 Emergency in India:\n• 112: police, fire, medical\n• 108: ambulance\n• 1363: tourist helpline\n• 1091: women's helpline\nOpen Menu → SOS & safety to call or message your trusted contact."
        if (has("visa", "passport", "from the us", "from usa", "foreigner", "america"))
            return "🛂 Welcome! Before you fly:\n• Most visitors need a visa. Use only the official site indianvisaonline.gov.in and check current rules there.\n• Keep your passport and visa with you; hotels must record them.\n• Plugs are types C, D and M at 230 V.\n• Open Menu → Arrival guide for SIM, money and airport tips, then add an airport pickup to My Trip."
        if (has("airport", "pickup", "cab", "taxi", "driver"))
            return "🚕 Open Packages → Cabs. You can request an airport pickup or a car with driver. Add it to My Trip with your hotel so everything is requested together. Agree the fare before the ride, and check the car number."
        if (has("hotel", "stay", "room", "homestay"))
            return "🏨 Open Packages → Hotels. Check the city, price per night and facilities, then send a request. Nothing is confirmed until the partner accepts. Pay only after written confirmation."
        if (has("eat", "food", "water", "stomach", "restaurant", "veg"))
            return "🍛 Eat freshly cooked, hot food from busy places. Drink sealed or filtered water and go easy on ice and cut fruit at first. Say \"not spicy, please\" if you need to. Carry ORS. For high fever, blood or symptoms that keep getting worse, see a doctor."
        if (has("money", "cash", "tip", "currency", "dollar", "upi", "card", "pay"))
            return "💰 The currency is the Indian rupee (₹). Cards work in many hotels and large shops; carry small cash for autos and stalls. Tipping is optional; about 10% at restaurants is generous if no service charge is added. You can switch the app to show US dollar estimates in Menu."
        if (has("sim", "internet", "phone plan", "wifi"))
            return "📶 You can buy a prepaid SIM at major airports or phone stores, usually with passport, visa and a photo. Activation can take a few hours. Check that your phone is unlocked, or use an eSIM from your home provider."
        if (has("etiquette", "dress", "wear", "temple rules", "clothes"))
            return "🛕 At temples, mosques and gurudwaras: cover shoulders and knees, remove shoes, and cover your head where asked. Ask before taking photos. Some places do not allow leather items or phones."
        if (has("book", "how do i", "how to use", "app"))
            return "📖 1. Open Packages and pick a stay, cab, table, guide or package.\n2. Tap Book now, or add several to My Trip.\n3. Sign in and send the request.\n4. Watch Plan → My bookings. The partner confirms, then you pay."
        if (has("flight", "train", "bus", "metro"))
            return "✈️ Flight, train and bus tickets are not sold in this app yet. Book those on the official airline or railway sites, then add your pickup, stay and guide here."
        if (has("joke")) return "😄 Why did the suitcase go to a counsellor? Too much emotional baggage."
        if (Regex("\\b(namaste|hello|hi|hey)\\b").containsMatchIn(q))
            return "🙏 Namaste! I am your Travel Saathi. Ask me about places, stays, food, safety or how to book. Where would you like to go?"

        val named = places.filter { has(it.name.lowercase()) }.maxByOrNull { it.name.length }
        if (named != null) {
            return "📍 ${named.name}, ${named.state}\n• Best time: ${named.bestMonths.ifBlank { "check the season" }}\n• Suggested: ${named.typicalDays} days\n" +
                "• See: ${named.highlights.joinToString(", ")}\n• Sample budget: about ${inr(samplePerDay(named.type, 1))} per person per day (estimate)" +
                (if (named.note.isBlank()) "" else "\nℹ️ ${named.note}")
        }
        val type = typeWords.entries.firstOrNull { has(it.key) }?.value
        if (type != null) {
            val picks = places.filter { it.type == type }.take(5)
            if (picks.isNotEmpty()) return "✨ Ideas for you:\n" + picks.joinToString("\n") { "• ${it.name}, ${it.state} (${it.bestMonths})" } + "\nTell me one name to hear more."
        }
        return "🤖 I am in Guide mode, so I know places, stays, cabs, food, visas, money, safety and how to book. Try a place name like \"Jaipur\" or \"Suggest a beach trip\". Open questions work once live AI is switched on."
    }
}
