// Turns photo references into loadable addresses, and shrinks gallery photos before upload.
package com.travelos.india.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import com.travelos.india.BuildConfig
import java.io.ByteArrayOutputStream
import kotlin.math.max

private val NAMED_ART = setOf("agra", "jaipur", "varanasi", "delhi", "amritsar", "udaipur", "munnar")

/** Sample pictures bundled in the app that partners and the owner may pick. */
val SAMPLE_PHOTOS = listOf("hotel", "restaurant", "cab", "guide", "package") +
    listOf("agra", "jaipur", "varanasi", "delhi", "amritsar", "udaipur", "munnar").map { "place-$it" } +
    listOf("hill", "snow", "temple", "beach", "heritage", "wildlife", "desert", "nature", "adventure", "island", "circuit", "city").map { "type-$it" }

fun Place.photoRef(): String = photo.ifBlank { if (id in NAMED_ART) "asset:place-$id.jpg" else "asset:type-$type.jpg" }

fun Listing.coverRef(): String = photos.firstOrNull() ?: "asset:$type.jpg"

fun photoModel(ref: String): String = when {
    ref.startsWith("asset:") -> "file:///android_asset/photos/" + ref.removePrefix("asset:")
    ref.startsWith("/photos/") -> BuildConfig.API_BASE_URL + ref
    else -> ref
}

fun mergePlaces(seed: List<Place>, edits: List<Place>): List<Place> {
    val byId = edits.associateBy { it.id }
    val known = seed.map { it.id }.toSet()
    return edits.filter { it.id !in known } + seed.map { byId[it.id] ?: it }
}

/** Reads a picked photo, fixes rotation, limits it to 1280 px and keeps it under the 1.5 MB server limit. */
fun compressPhoto(context: Context, uri: Uri): ByteArray {
    fun open() = context.contentResolver.openInputStream(uri) ?: throw ApiException("Could not open that photo")
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1280) sample *= 2
    val source = open().use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
        ?: throw ApiException("That file is not a photo")
    val degrees = runCatching {
        open().use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }
    }.getOrDefault(0f)
    val scale = minOf(1f, 1280f / max(source.width, source.height))
    val matrix = Matrix().apply { postScale(scale, scale); postRotate(degrees) }
    val bitmap = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    var quality = 84
    while (true) {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        if (out.size() <= 1_400_000 || quality <= 40) return out.toByteArray()
        quality -= 12
    }
}
