package com.meutreino.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.meutreino.app.TreinoApp

@Composable
fun TreinoNavHost(openSessionId: Long?, onSessionOpened: () -> Unit) {
    val nav = rememberNavController()
    val idArg = listOf(navArgument("id") { type = NavType.LongType })
    val context = LocalContext.current

    // Pede permissão de notificação uma vez (Android 13+), para o cronômetro e os lembretes.
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val prefs = (context.applicationContext as TreinoApp).prefs
        if (Build.VERSION.SDK_INT >= 33 && !prefs.askedNotifications) {
            prefs.askedNotifications = true
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Abre o treino quando o app é aberto pela notificação do descanso
    LaunchedEffect(openSessionId) {
        if (openSessionId != null) {
            val current = nav.currentBackStackEntry?.arguments?.getLong("id")
            val onSession = nav.currentDestination?.route == "session/{id}"
            if (!(onSession && current == openSessionId)) nav.navigate("session/$openSessionId")
            onSessionOpened()
        }
    }

    val openTab: (MainTab) -> Unit = { tab ->
        nav.navigate(tab.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val back: () -> Unit = { nav.popBackStack() }
    val openSession: (Long) -> Unit = { nav.navigate("session/$it") }

    NavHost(
        navController = nav,
        startDestination = MainTab.HOME.route,
        enterTransition = { fadeIn() + slideInHorizontally { it / 12 } },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { fadeOut() + slideOutHorizontally { it / 12 } },
    ) {
        composable(MainTab.HOME.route) {
            HomeScreen(
                onTab = openTab,
                onOpenSession = openSession,
                onOpenSettings = { nav.navigate("settings") },
                onOpenPhotoMode = { nav.navigate("photos?routine=-1") },
            )
        }
        composable(MainTab.ROUTINES.route) {
            RoutinesScreen(
                onTab = openTab,
                onOpenRoutine = { nav.navigate("routine/$it") },
                onOpenSession = openSession,
                onImport = { nav.navigate("import") },
            )
        }
        composable(MainTab.EXERCISES.route) {
            ExercisesScreen(
                onTab = openTab,
                onOpenExercise = { nav.navigate("exercise/$it") },
                onOpenPhotoMode = { nav.navigate("photos?routine=-1") },
            )
        }
        composable(MainTab.PROGRESS.route) {
            ProgressScreen(onTab = openTab, onOpenSession = openSession)
        }
        composable("routine/{id}", arguments = idArg) {
            RoutineEditScreen(
                onBack = back,
                onOpenExercise = { nav.navigate("exercise/$it") },
                onOpenPhotoMode = { nav.navigate("photos?routine=$it") },
            )
        }
        composable("exercise/{id}", arguments = idArg) {
            ExerciseDetailScreen(onBack = back)
        }
        composable("session/{id}", arguments = idArg) {
            SessionScreen(onBack = back, onOpenExercise = { nav.navigate("exercise/$it") })
        }
        composable(
            "photos?routine={routine}",
            arguments = listOf(navArgument("routine") {
                type = NavType.LongType
                defaultValue = -1L
            }),
        ) {
            PhotoModeScreen(onBack = back, onOpenExercise = { nav.navigate("exercise/$it") })
        }
        composable("import") {
            ImportScreen(onBack = back, onDone = back)
        }
        composable("settings") {
            SettingsScreen(onBack = back)
        }
    }
}
