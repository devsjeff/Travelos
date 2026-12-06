// Small things remembered on the phone: sign-in, preferences, My Trip, chat and the last catalog.
package com.travelos.india.data

import android.content.Context
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable data class Contact(val name: String = "", val phone: String = "", val email: String = "", val nationality: String = "")

class LocalStore(private val context: Context, catalogKey: String) {
    private val prefs = context.getSharedPreferences("travelos", Context.MODE_PRIVATE)
    private val catalogFile = File(context.filesDir, "catalog-$catalogKey.json")

    private inline fun <reified T> read(key: String): T? = prefs.getString(key, null)?.let { runCatching { AppJson.decodeFromString<T>(it) }.getOrNull() }
    private inline fun <reified T> write(key: String, value: T?) =
        prefs.edit().apply { if (value == null) remove(key) else putString(key, AppJson.encodeToString(value)) }.apply()

    var session: Session? get() = read("session"); set(value) = write("session", value)
    var trip: List<TripItem> get() = read("trip") ?: emptyList(); set(value) = write("trip", value)
    var contact: Contact get() = read("contact") ?: Contact(); set(value) = write("contact", value)
    var emergency: Contact get() = read("emergency") ?: Contact(); set(value) = write("emergency", value)
    var chat: List<ChatMessage> get() = read("chat") ?: emptyList(); set(value) = write("chat", value.takeLast(60))

    var currency: String get() = prefs.getString("currency", "INR")!!; set(value) = prefs.edit().putString("currency", value).apply()
    var light: Boolean get() = prefs.getBoolean("light", false); set(value) = prefs.edit().putBoolean("light", value).apply()
    var accent: String get() = prefs.getString("accent", "classic")!!; set(value) = prefs.edit().putString("accent", value).apply()

    fun cachedCatalog(): Catalog? = runCatching { AppJson.decodeFromString<Catalog>(catalogFile.readText()) }.getOrNull()
    fun cacheCatalog(catalog: Catalog) { runCatching { catalogFile.writeText(AppJson.encodeToString(catalog)) } }

    private fun asset(name: String) = context.assets.open(name).bufferedReader().use { it.readText() }
    fun seedPlaces(): List<Place> = AppJson.decodeFromString(asset("places_seed.json"))
    fun defaultSettings(): AppSettings = runCatching { AppJson.decodeFromString<AppSettings>(asset("public_config.json")) }.getOrDefault(AppSettings())
}
