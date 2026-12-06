package com.travelos.india

import com.travelos.india.core.addDays
import com.travelos.india.core.today
import com.travelos.india.data.ApiException
import com.travelos.india.data.AppSettings
import com.travelos.india.data.BookingRequest
import com.travelos.india.data.CloudApi
import com.travelos.india.data.Listing
import com.travelos.india.data.Place
import com.travelos.india.data.RegisterRequest
import java.io.File
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * The app's server connection against a running backend. Skipped unless these are set:
 * TOS_API (for example http://127.0.0.1:8787, from `npm run local`) and TOS_OWNER_CODE.
 * Use only with a local or test server: it creates accounts and listings.
 */
class CloudModeTest {
    private var token: String? = null

    @Test fun everyCallWorksAgainstTheRealWorker() {
        val url = System.getenv("TOS_API").orEmpty()
        val code = System.getenv("TOS_OWNER_CODE").orEmpty()
        assumeTrue("set TOS_API and TOS_OWNER_CODE to run", url.isNotBlank() && code.isNotBlank())
        val api = CloudApi(url) { token }
        val run = UUID.randomUUID().toString().take(8)
        val password = "test-${UUID.randomUUID()}"
        fun person(role: String, name: String) = RegisterRequest("$name-$run@example.test", password, "Test $name", "+91 90000 00000", "India", role)

        runBlocking {
            val partner = api.register(person("partner", "partner"))
            val traveller = api.register(person("traveller", "traveller"))
            val owner = api.register(person("traveller", "owner"))
            assertEquals(partner.user.id, api.login("partner-$run@example.test", password).user.id)

            token = owner.token
            assertEquals("owner", api.claimOwner(code).role)

            token = partner.token
            assertEquals("partner", api.me().role)
            val photo = api.uploadPhoto(File("src/main/assets/photos/hotel.jpg").readBytes())
            assertTrue(photo.startsWith("/photos/"))
            val saved = api.saveListing(
                Listing(
                    type = "hotel", title = "Cloud Test Rooms $run", city = "Udaipur", state = "Rajasthan", price = 2000, unit = "night",
                    phone = "+91 90000 00000", tags = listOf("WiFi"), details = mapOf("Rooms" to "Double"), photos = listOf(photo),
                ),
            )
            assertEquals("pending", saved.status)
            assertEquals(2100, api.saveListing(saved.copy(price = 2100)).price)
            assertTrue(api.myListings().any { it.id == saved.id })

            token = owner.token
            assertTrue(api.adminListings().any { it.id == saved.id })
            api.reviewListing(saved.id, "approved", "Checked")
            assertTrue(api.catalog().listings.any { it.id == saved.id && it.photos == listOf(photo) })

            token = traveller.token
            val date = addDays(today(), 30)
            val booking = api.createBooking(
                BookingRequest(saved.id, "trip_$run", date, addDays(date, 2), 2, 1, "Alex Test", "+1 555 010 0100", "", "United States", "", ""),
            )
            assertEquals(4200, booking.total)
            assertTrue(api.bookings("traveller").any { it.id == booking.id })

            token = partner.token
            assertTrue(api.bookings("partner").any { it.id == booking.id })
            assertEquals("confirmed", api.setBookingStatus(booking.id, "confirmed", "See you").status)

            token = owner.token
            assertTrue(api.bookings("owner").any { it.id == booking.id })
            val place = Place("test-$run", "Test Place", "Goa", "beach", "Nov–Feb", 2, listOf("Beach walk"), "", "", true)
            api.savePlace(place)
            assertTrue(api.catalog().places.any { it.id == place.id && it.hidden })
            api.deletePlace(place.id)
            assertFalse(api.catalog().places.any { it.id == place.id })
            api.saveSettings(AppSettings(company = "Travel OS India", usdRate = "85", announcement = "Hello $run"))
            assertEquals("Hello $run", api.catalog().config.announcement)
            api.saveSettings(AppSettings(company = "Travel OS India", usdRate = "85"))
            assertTrue(api.changeLog().isNotEmpty())

            token = traveller.token
            api.deleteAccount()
            assertThrows(ApiException::class.java) { runBlocking { api.me() } }
        }
    }
}
