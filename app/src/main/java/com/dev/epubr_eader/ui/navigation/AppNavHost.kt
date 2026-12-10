package com.dev.epubr_eader.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.dev.epubr_eader.ui.screen.library.LibraryScreen
import com.dev.epubr_eader.ui.screen.reader.ReaderScreen
import kotlinx.serialization.Serializable

@Serializable
data object LibraryRoute

@Serializable
data class ReaderRoute(val bookId: String)

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = LibraryRoute,
    ) {
        composable<LibraryRoute> {
            LibraryScreen(
                onOpenBook = { navController.navigate(ReaderRoute(it)) },
            )
        }
        composable<ReaderRoute> {
            ReaderScreen(
                onBack = { navController.popBackStack() },
            )
        }
    }
}
