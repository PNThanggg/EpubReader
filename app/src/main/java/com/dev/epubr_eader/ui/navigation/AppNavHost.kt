package com.dev.epubr_eader.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.dev.epubr_eader.ui.component.ink.PaperBackground
import com.dev.epubr_eader.ui.screen.library.LibraryScreen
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
        composable<ReaderRoute> { entry ->
            // Placeholder until the reader screen exists (Task 10).
            PaperBackground(
                modifier = Modifier.fillMaxSize(),
            ) {
                Text(
                    text = entry.toRoute<ReaderRoute>().bookId,
                    modifier = Modifier.statusBarsPadding(),
                )
            }
        }
    }
}
