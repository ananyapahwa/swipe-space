package com.ananya.swipespace.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ananya.swipespace.data.media.MediaFilter
import com.ananya.swipespace.permissions.MediaAccess
import com.ananya.swipespace.ui.home.HomeScreen
import com.ananya.swipespace.ui.review.ReviewScreen
import com.ananya.swipespace.ui.deck.DeckScreen

/** Names of every screen. Trash is added in step (e). */
object Routes {
    const val HOME = "home"
    const val DECK = "deck/{filter}"
    fun deck(filter: MediaFilter) = "deck/${filter.name}"
    const val REVIEW = "review"
}

@Composable
fun SwipeSpaceNavHost(access: MediaAccess, onRequestMoreAccess: () -> Unit) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                access = access,
                onRequestMoreAccess = onRequestMoreAccess,
                onStart = { filter -> navController.navigate(Routes.deck(filter)) },
                onReview = { navController.navigate(Routes.REVIEW) },
            )
        }
        composable(Routes.DECK, arguments = listOf(navArgument("filter") { type = NavType.StringType })) { entry ->
            val filter = MediaFilter.valueOf(entry.arguments?.getString("filter") ?: MediaFilter.All.name)
            DeckScreen(
                filter = filter,
                access = access,
                onBack = { navController.popBackStack() },
                onReview = { navController.navigate(Routes.REVIEW) },
            )
        }
        composable(Routes.REVIEW) {
            ReviewScreen(onBack = { navController.popBackStack() })
        }
    }
}
