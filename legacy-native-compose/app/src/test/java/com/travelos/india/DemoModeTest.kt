package com.travelos.india

import com.travelos.india.core.addDays
import com.travelos.india.core.estimateTotal
import com.travelos.india.core.today
import com.travelos.india.core.validateBooking
import com.travelos.india.data.ApiException
import com.travelos.india.data.AppSettings
import com.travelos.india.data.BookingRequest
import com.travelos.india.data.DemoApi
import com.travelos.india.data.Listing
import com.travelos.india.data.RegisterRequest
import com.travelos.india.data.sameState
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoModeTest {
    private val folder = Files.createTempDirectory("travelos").toFile()
    private var token: String? = null
    private fun api() = DemoApi(folder, AppSettings(company = "Test")) { token }

    @Test fun estimatesFollowTheUnit() {
        assertEquals(3000, estimateTotal(1000, "person", "2030-01-10", "", 3, 1))
        assertEquals(6000, estimateTotal(1000, "night", "2030-01-10", "2030-01-13", 2, 2))
        assertEquals(3000, estimateTotal(1000, "day", "2030-01-10", "2030-01-12", 2, 1))
        assertEquals(2000, estimateTotal(1000, "trip", "2030-01-10", "", 5, 2))
        assertEquals(0, estimateTotal(14, "km", "2030-01-10", "", 2, 1))
    }

    @Test fun weatherOnlyUsesAPlaceInTheRightState() {
        assertTrue(sameState("Himachal Pradesh", "Himachal Pradesh"))
        assertTrue(sameState("Jammu and Kashmir", "Jammu & Kashmir"))
        assertFalse(sameState("Tamil Nadu", "Himachal Pradesh"))
        assertFalse(sameState("", "Goa"))
    }

    @Test fun pastDatesAreRefused() {
        val request = BookingRequest("x", "", "2020-01-01", "", 1, 1, "Alex", "+1 555 010 0100", "", "", "", "")
        assertEquals("The date is in the past", validateBooking(request))
    }

    @Test fun partnerListingIsCheckedThenBooked() = runBlocking {
        val api = api()

        val partner = api.register(RegisterRequest("p@example.test", "password-1", "Ravi", "+91 90000 00000", "India", "partner"))
        token = partner.token
        val saved = api.saveListing(Listing(type = "hotel", title = "Lake Rooms", city = "Udaipur", price = 2000, unit = "night", phone = "+91 90000 00000"))
        assertEquals("pending", saved.status)
        assertFalse(api.catalog().listings.any { it.id == saved.id })
        assertThrows(ApiException::class.java) { runBlocking { api.reviewListing(saved.id, "approved", "") } }

        token = api.demoSignIn("owner").token
        api.reviewListing(saved.id, "approved", "")
        assertTrue(api.catalog().listings.any { it.id == saved.id })

        val traveller = api.demoSignIn("traveller")
        token = traveller.token
        val date = addDays(today(), 30)
        val booking = api.createBooking(
            BookingRequest(saved.id, "", date, addDays(date, 2), 2, 1, "Alex", "+1 555 010 0100", "", "United States", "", ""),
        )
        assertEquals(4000, booking.total)
        assertThrows(ApiException::class.java) { runBlocking { api.setBookingStatus(booking.id, "confirmed", "") } }

        token = partner.token
        assertEquals("confirmed", api.setBookingStatus(booking.id, "confirmed", "See you").status)

        // A new instance reads the same file: data survives an app restart.
        token = traveller.token
        assertEquals("confirmed", api().bookings("traveller").first().status)

        token = partner.token
        val login = api().login("P@Example.test", "password-1")
        assertNotNull(login.user)
        assertThrows(ApiException::class.java) { runBlocking { api().login("p@example.test", "wrong-password") } }
        Unit
    }

    @Test fun aNameChangeGoesBackToReviewButAPriceChangeStaysLive() = runBlocking {
        val api = api()
        token = api.demoSignIn("partner").token
        val live = api.myListings().first { it.status == "approved" }
        assertEquals("approved", api.saveListing(live.copy(price = live.price + 100)).status)
        assertEquals("pending", api.saveListing(live.copy(title = "A new name")).status)
        Unit
    }
}
