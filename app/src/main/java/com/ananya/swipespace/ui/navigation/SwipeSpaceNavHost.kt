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
import com.ananya.swipespace.ui.largest.LargestFilesScreen

/** Names of every screen. Deck, Review and Trash are added in later steps. */
object Routes {
    const val HOME = "home"
    const val LARGEST = "largest/{filter}"
    fun largest(filter: MediaFilter) = "largest/${filter.name}"
}

@Composable
fun SwipeSpaceNavHost(access: MediaAccess, onRequestMoreAccess: () -> Unit) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                access = access,
                onRequestMoreAccess = onRequestMoreAccess,
                onShowLargest = { filter -> navController.navigate(Routes.largest(filter)) },
            )
        }
        composable(Routes.LARGEST, arguments = listOf(navArgument("filter") { type = NavType.StringType })) { entry ->
            val filter = MediaFilter.valueOf(entry.arguments?.getString("filter") ?: MediaFilter.All.name)
            LargestFilesScreen(filter = filter, access = access, onBack = { navController.popBackStack() })
        }
    }
}
