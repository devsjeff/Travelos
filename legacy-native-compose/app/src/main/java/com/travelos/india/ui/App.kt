// Navigation and the website's bottom bar: Home, Plan, Saathi, Packages, Menu.
package com.travelos.india.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.travelos.india.ui.screens.ArrivalGuideScreen
import com.travelos.india.ui.screens.AuthScreen
import com.travelos.india.ui.screens.BookScreen
import com.travelos.india.ui.screens.EditListingScreen
import com.travelos.india.ui.screens.EditPlaceScreen
import com.travelos.india.ui.screens.ExploreScreen
import com.travelos.india.ui.screens.HomeScreen
import com.travelos.india.ui.screens.ListingScreen
import com.travelos.india.ui.screens.MenuScreen
import com.travelos.india.ui.screens.OwnerScreen
import com.travelos.india.ui.screens.PartnerScreen
import com.travelos.india.ui.screens.PlaceScreen
import com.travelos.india.ui.screens.SaathiScreen
import com.travelos.india.ui.screens.SosScreen
import com.travelos.india.ui.screens.TripScreen
import com.travelos.india.ui.theme.Tos

/** Route strings, so screens do not build them by hand. */
object Routes {
    const val HOME = "home"
    const val TRIP = "trip"
    const val SAATHI = "saathi"
    const val EXPLORE = "explore"
    const val MENU = "menu"
    const val PARTNER = "partner"
    const val OWNER = "owner"
    const val GUIDE = "guide"
    const val SOS = "sos"
    fun trip(tab: Int) = "$TRIP?tab=$tab"
    fun explore(tab: Int = 0, query: String = "") = "$EXPLORE?tab=$tab&q=${Uri.encode(query)}"
    fun place(id: String) = "place/${Uri.encode(id)}"
    fun listing(id: String) = "listing/${Uri.encode(id)}"
    fun book(id: String) = "book/${Uri.encode(id)}"
    fun auth(partner: Boolean = false) = "auth?partner=$partner"
    fun editListing(id: String = "new", type: String = "hotel") = "edit-listing/${Uri.encode(id)}?type=$type"
    fun editPlace(id: String = "new") = "edit-place/${Uri.encode(id)}"
}

private data class Tab(val route: String, val icon: String, val label: String)

private val TABS = listOf(
    Tab(Routes.HOME, "🏠", "Home"), Tab(Routes.TRIP, "🧭", "Plan"), Tab(Routes.SAATHI, "🤖", "Saathi"),
    Tab(Routes.EXPLORE, "🧳", "Packages"), Tab(Routes.MENU, "☰", "Menu"),
)

@Composable
fun AppRoot(viewModel: AppViewModel) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val current = nav.currentBackStackEntryAsState().value?.destination?.route.orEmpty()
    LaunchedEffect(Unit) { viewModel.messages.collect { snackbar.showSnackbar(it) } }

    val go: (String) -> Unit = { route -> nav.navigate(route) { launchSingleTop = true } }
    val back: () -> Unit = { if (!nav.popBackStack()) nav.navigate(Routes.HOME) }
    fun openTab(route: String) = nav.navigate(route) {
        popUpTo(Routes.HOME) { inclusive = route == Routes.HOME }
        launchSingleTop = true
    }

    Scaffold(
        containerColor = Tos.c.bg,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Column(Modifier.fillMaxWidth().background(Tos.c.navy).navigationBarsPadding()) {
                HorizontalDivider(color = Tos.c.line)
                Row(Modifier.fillMaxWidth().height(62.dp)) {
                    TABS.forEach { tab ->
                        val selected = current.startsWith(tab.route)
                        val badge = if (tab.route == Routes.TRIP && viewModel.state.trip.isNotEmpty()) " ${viewModel.state.trip.size}" else ""
                        Column(
                            Modifier.weight(1f).height(62.dp).clickable { openTab(tab.route) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(tab.icon, fontSize = 21.sp, color = Tos.c.text, modifier = Modifier.padding(top = 7.dp))
                            Text(tab.label + badge, style = MaterialTheme.typography.labelSmall, color = if (selected) Tos.c.accent else Tos.c.muted)
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.fillMaxSize()) {
                composable(Routes.HOME) { HomeScreen(viewModel, go) }
                composable("${Routes.TRIP}?tab={tab}", listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })) {
                    TripScreen(viewModel, go, it.arguments?.getInt("tab") ?: 0)
                }
                composable(Routes.SAATHI) { SaathiScreen(viewModel) }
                composable(
                    "${Routes.EXPLORE}?tab={tab}&q={q}",
                    listOf(
                        navArgument("tab") { type = NavType.IntType; defaultValue = 0 },
                        navArgument("q") { type = NavType.StringType; defaultValue = "" },
                    ),
                ) { ExploreScreen(viewModel, go, it.arguments?.getInt("tab") ?: 0, it.arguments?.getString("q").orEmpty()) }
                composable(Routes.MENU) { MenuScreen(viewModel, go) }
                composable("place/{id}") { PlaceScreen(viewModel, it.arguments?.getString("id").orEmpty(), go, back) }
                composable("listing/{id}") { ListingScreen(viewModel, it.arguments?.getString("id").orEmpty(), go, back) }
                composable("book/{id}") { BookScreen(viewModel, it.arguments?.getString("id").orEmpty(), go, back) }
                composable("auth?partner={partner}", listOf(navArgument("partner") { type = NavType.BoolType; defaultValue = false })) {
                    AuthScreen(viewModel, it.arguments?.getBoolean("partner") ?: false, back)
                }
                composable(Routes.PARTNER) { PartnerScreen(viewModel, go, back) }
                composable("edit-listing/{id}?type={type}", listOf(navArgument("type") { type = NavType.StringType; defaultValue = "hotel" })) {
                    EditListingScreen(viewModel, it.arguments?.getString("id") ?: "new", it.arguments?.getString("type") ?: "hotel", back)
                }
                composable(Routes.OWNER) { OwnerScreen(viewModel, go, back) }
                composable("edit-place/{id}") { EditPlaceScreen(viewModel, it.arguments?.getString("id") ?: "new", back) }
                composable(Routes.GUIDE) { ArrivalGuideScreen(go, back) }
                composable(Routes.SOS) { SosScreen(viewModel, back) }
            }
            if (viewModel.state.busy > 0) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter), color = Tos.c.accent)
        }
    }
}
