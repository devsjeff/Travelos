// Made-up sample listings for demo mode. Every one is flagged demo = true and shown with a DEMO tag.
package com.travelos.india.data

object DemoSeed {
    const val TRAVELLER = "demo-traveller"
    const val PARTNER = "demo-partner"
    const val OWNER = "demo-owner"
    private const val NOTE = "Sample listing for trying the app. Not a real business."
    private const val NO_PHONE = "0000000000"

    val users = listOf(
        User(TRAVELLER, "traveller@demo.local", "Alex (demo traveller)", "+1 555 010 0100", "United States", "traveller"),
        User(PARTNER, "partner@demo.local", "Demo Partner", NO_PHONE, "India", "partner"),
        User(OWNER, "owner@demo.local", "Demo Owner", NO_PHONE, "India", "owner"),
    )

    private fun item(
        id: String, type: String, title: String, city: String, state: String, price: Int, unit: String, about: String,
        photos: List<String>, tags: List<String>, details: Map<String, String>, status: String = "approved",
    ) = Listing(
        id = id, type = type, title = title, city = city, state = state, description = "$about $NOTE", price = price, unit = unit,
        phone = NO_PHONE, tags = tags, details = details, photos = photos.map { "asset:$it.jpg" }, status = status, demo = true, ownerId = PARTNER,
    )

    val listings = listOf(
        item("demo-pkg-golden", "package", "Golden Triangle, 6 days", "Delhi", "Delhi", 28500, "person",
            "Delhi, Agra and Jaipur with hotel, breakfast and a car with driver.",
            listOf("place-agra", "place-jaipur", "place-delhi", "package"), listOf("Foreigners welcome", "Airport pickup", "Breakfast"),
            mapOf("Duration" to "5 nights / 6 days", "Includes" to "Hotel, breakfast, car with driver", "Excludes" to "Flights, monument tickets",
                "Day by day" to "1: Arrive Delhi\n2: Old and New Delhi\n3: Drive to Agra, Taj Mahal\n4: Drive to Jaipur\n5: Amber Fort and bazaars\n6: Return to Delhi")),
        item("demo-pkg-yatra", "package", "Varanasi & Ayodhya Yatra, 4 days", "Varanasi", "Uttar Pradesh", 12500, "person",
            "Ganga aarti, temples and a day in Ayodhya.", listOf("place-varanasi", "type-temple"), listOf("Seniors friendly", "Veg meals"),
            mapOf("Duration" to "3 nights / 4 days", "Includes" to "Stay, breakfast, local cab", "Excludes" to "Train or flight")),
        item("demo-pkg-manali", "package", "Manali Snow Break, 5 days", "Manali", "Himachal Pradesh", 14900, "person",
            "Hills, snow points and old Manali cafés.", listOf("type-snow", "type-hill"), listOf("Couples", "Families"),
            mapOf("Duration" to "4 nights / 5 days", "Includes" to "Stay, breakfast and dinner", "Excludes" to "Permits, adventure rides")),
        item("demo-hotel-delhi", "hotel", "Courtyard Homestay", "Delhi", "Delhi", 2800, "night",
            "Quiet family-run rooms near a metro station.", listOf("hotel", "place-delhi"), listOf("WiFi", "AC", "Foreigners welcome"),
            mapOf("Rooms" to "Double, family", "Facilities" to "WiFi, AC, hot water, breakfast", "Check-in / out" to "1 PM / 11 AM")),
        item("demo-hotel-agra", "hotel", "Taj View Stay", "Agra", "Uttar Pradesh", 3500, "night",
            "Rooftop with a view towards the Taj Mahal.", listOf("hotel", "place-agra"), listOf("WiFi", "Rooftop", "English speaking"),
            mapOf("Rooms" to "Double, triple", "Facilities" to "WiFi, AC, rooftop café")),
        item("demo-hotel-jaipur", "hotel", "Pink City Haveli", "Jaipur", "Rajasthan", 4200, "night",
            "Heritage-style rooms around a courtyard.", listOf("hotel", "place-jaipur"), listOf("Parking", "Veg food", "Foreigners welcome"),
            mapOf("Rooms" to "Deluxe, suite", "Facilities" to "AC, parking, courtyard dinner")),
        item("demo-hotel-varanasi", "hotel", "Ghat Side Guest House", "Varanasi", "Uttar Pradesh", 1900, "night",
            "Simple rooms a short walk from the river.", listOf("hotel", "place-varanasi"), listOf("Budget", "WiFi"),
            mapOf("Rooms" to "Single, double", "Facilities" to "WiFi, hot water")),
        item("demo-food-lucknow", "restaurant", "Awadhi Kitchen", "Lucknow", "Uttar Pradesh", 450, "person",
            "Kebabs, biryani and kulfi.", listOf("restaurant"), listOf("Family seating", "Veg options"),
            mapOf("Cuisine" to "Awadhi, North Indian", "Opening hours" to "12 PM – 11 PM", "Food" to "Veg and non-veg")),
        item("demo-food-jaipur", "restaurant", "Rajasthani Thali House", "Jaipur", "Rajasthan", 600, "person",
            "Unlimited thali with dal baati churma.", listOf("restaurant", "place-jaipur"), listOf("Pure veg", "Mild spice on request"),
            mapOf("Cuisine" to "Rajasthani", "Opening hours" to "11 AM – 10 PM", "Food" to "Pure veg")),
        item("demo-food-delhi", "restaurant", "Old Delhi Food Table", "Delhi", "Delhi", 800, "person",
            "A seated tasting of Old Delhi favourites.", listOf("restaurant", "place-delhi"), listOf("Filtered water", "English menu"),
            mapOf("Cuisine" to "Mughlai, street classics", "Opening hours" to "1 PM – 10 PM")),
        item("demo-cab-airport", "cab", "Delhi Airport Pickup", "Delhi", "Delhi", 1500, "trip",
            "Driver waits at arrivals with your name board.", listOf("cab"), listOf("Airport pickup", "24x7", "English speaking"),
            mapOf("Vehicle" to "Sedan AC", "Seats" to "4", "Service area" to "Delhi airport to city")),
        item("demo-cab-triangle", "cab", "Car with Driver, Golden Triangle", "Delhi", "Delhi", 3500, "day",
            "Same driver for the whole route.", listOf("cab", "place-agra"), listOf("Outstation", "AC"),
            mapOf("Vehicle" to "SUV AC", "Seats" to "6", "Service area" to "Delhi, Agra, Jaipur")),
        item("demo-cab-lucknow", "cab", "Lucknow City Cab", "Lucknow", "Uttar Pradesh", 14, "km",
            "City rides and trips to Ayodhya.", listOf("cab"), listOf("Local", "Outstation"),
            mapOf("Vehicle" to "Sedan", "Seats" to "4", "Service area" to "Lucknow, Kanpur, Ayodhya")),
        item("demo-guide-agra", "guide", "Heritage Guide in English", "Agra", "Uttar Pradesh", 2000, "day",
            "Taj Mahal and Agra Fort with history stories.", listOf("guide", "place-agra"), listOf("English speaking", "Photography help"),
            mapOf("Languages" to "English, Hindi", "Speciality" to "Mughal history")),
        item("demo-guide-varanasi", "guide", "Morning Ghat Walk", "Varanasi", "Uttar Pradesh", 700, "person",
            "Sunrise walk and boat ride explained.", listOf("guide", "place-varanasi"), listOf("Small groups", "English speaking"),
            mapOf("Languages" to "English, Hindi", "Speciality" to "Rituals and old lanes")),
        item("demo-hotel-pending", "hotel", "Beach Lane Homestay", "North Goa", "Goa", 3100, "night",
            "Newly submitted, waiting for the owner to check.", listOf("type-beach", "hotel"), listOf("Near beach"),
            mapOf("Rooms" to "Double"), status = "pending"),
    )
}
