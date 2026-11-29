package com.meutreino.app.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

@Composable
fun TreinoNavHost() {
    val nav = rememberNavController()
    val idArg = listOf(navArgument("id") { type = NavType.LongType })

    val openTab: (MainTab) -> Unit = { tab ->
        nav.navigate(tab.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val back: () -> Unit = { nav.popBackStack() }

    NavHost(navController = nav, startDestination = MainTab.ROUTINES.route) {
        composable(MainTab.ROUTINES.route) {
            RoutinesScreen(
                onTab = openTab,
                onOpenRoutine = { nav.navigate("routine/$it") },
                onOpenSession = { nav.navigate("session/$it") },
            )
        }
        composable(MainTab.EXERCISES.route) {
            ExercisesScreen(
                onTab = openTab,
                onOpenExercise = { nav.navigate("exercise/$it") },
            )
        }
        composable(MainTab.HISTORY.route) {
            HistoryScreen(
                onTab = openTab,
                onOpenSession = { nav.navigate("session/$it") },
            )
        }
        composable("routine/{id}", arguments = idArg) {
            RoutineEditScreen(
                onBack = back,
                onOpenExercise = { nav.navigate("exercise/$it") },
            )
        }
        composable("exercise/{id}", arguments = idArg) {
            ExerciseDetailScreen(onBack = back)
        }
        composable("session/{id}", arguments = idArg) {
            SessionScreen(onBack = back)
        }
    }
}
