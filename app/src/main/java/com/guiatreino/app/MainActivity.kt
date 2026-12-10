package com.guiatreino.app

import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import com.guiatreino.app.ui.LocalThemeChoice
import com.guiatreino.app.ui.ThemeChoice
import com.guiatreino.app.ui.ThemeMode
import kotlinx.coroutines.delay
import java.time.LocalTime
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.guiatreino.app.data.Backup
import com.guiatreino.app.data.GuideExercise
import com.guiatreino.app.data.GuideLoader
import com.guiatreino.app.data.Library
import com.guiatreino.app.data.PhotoStore
import com.guiatreino.app.data.Settings
import com.guiatreino.app.ui.ExerciseScreen
import com.guiatreino.app.ui.GuiaTheme
import com.guiatreino.app.ui.HomeScreen
import com.guiatreino.app.ui.ImportController
import com.guiatreino.app.ui.ImportScreen
import com.guiatreino.app.ui.WebSearchScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val library = Library(applicationContext, GuideLoader.load(this))
        val store = PhotoStore(applicationContext)
        val settings = Settings(applicationContext)

        setContent {
            // Tema: sistema, pelo horário, claro ou escuro
            var themeMode by remember { mutableIntStateOf(settings.themeMode) }
            val systemDark = isSystemInDarkTheme()
            var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
            LaunchedEffect(themeMode) {
                while (themeMode == ThemeMode.BY_TIME) {
                    hour = LocalTime.now().hour
                    delay(60_000)
                }
            }
            val dark = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.BY_TIME -> hour !in 6..17
                else -> systemDark
            }
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            val themeChoice = ThemeChoice(themeMode) {
                themeMode = it
                settings.themeMode = it
            }
            CompositionLocalProvider(LocalThemeChoice provides themeChoice) {
            GuiaTheme(dark = dark) {
                val nav = rememberNavController()
                val scope = rememberCoroutineScope()
                val guide by library.guide.collectAsStateWithLifecycle()
                val photoMap by store.photos.collectAsStateWithLifecycle()
                val photosOf = { ex: GuideExercise -> store.photosFor(ex, photoMap) }
                val importer = remember { ImportController(applicationContext, library, scope) }
                var selected by remember { mutableIntStateOf(settings.selectedFicha) }
                var tab by remember { mutableIntStateOf(settings.selectedTab.coerceIn(0, 2)) }
                val setTab: (Int) -> Unit = {
                    tab = it
                    settings.selectedTab = it
                }
                val toast: (String) -> Unit = { msg -> Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show() }

                val bottomBar: @Composable () -> Unit = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
                        listOf(
                            Triple("Exercícios", Icons.Default.Category, 0),
                            Triple("Minhas fichas", Icons.Default.Assignment, 1),
                            Triple("Importar", Icons.Default.DocumentScanner, 2),
                        ).forEach { (label, icon, i) ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = { setTab(i) },
                                icon = { Icon(icon, contentDescription = null) },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            )
                        }
                    }
                }

                NavHost(
                    navController = nav,
                    startDestination = "home",
                    enterTransition = { fadeIn() + slideInHorizontally { it / 12 } },
                    exitTransition = { fadeOut() },
                ) {
                    composable("home") {
                        if (tab == 2) {
                            ImportScreen(
                                controller = importer,
                                guide = guide,
                                photosOf = photosOf,
                                onImported = {
                                    selected = 0
                                    settings.selectedFicha = 0
                                    setTab(1)
                                },
                                onExportBackup = { uri ->
                                    scope.launch {
                                        runCatching { Backup.export(applicationContext, uri, library, store) }
                                            .onSuccess { toast("Backup salvo: ${it.photos} fotos e ${it.fichas} fichas") }
                                            .onFailure { toast("Erro ao salvar o backup: ${it.message}") }
                                    }
                                },
                                onRestoreBackup = { uri ->
                                    scope.launch {
                                        runCatching { Backup.restore(applicationContext, uri, library, store) }
                                            .onSuccess {
                                                toast("Restaurado: ${it.photos} fotos e ${it.fichas} fichas")
                                                selected = 0
                                                setTab(1)
                                            }
                                            .onFailure { toast("Erro ao restaurar: ${it.message}") }
                                    }
                                },
                                bottomBar = bottomBar,
                            )
                        } else {
                            HomeScreen(
                                guide = guide,
                                photosOf = photosOf,
                                tab = tab,
                                selected = selected.coerceIn(0, (guide.fichas.size - 1).coerceAtLeast(0)),
                                onSelect = {
                                    selected = it
                                    settings.selectedFicha = it
                                },
                                onOpen = { id, ficha, item -> nav.navigate("exercise/$id?ficha=$ficha&item=$item") },
                                onRenameFicha = { i, name -> library.renameFicha(i, name) },
                                onDeleteFicha = { i ->
                                    library.deleteFicha(i)
                                    selected = 0
                                    settings.selectedFicha = 0
                                },
                                onApplySeriesToAll = { i, p ->
                                    library.applyPrescriptionToAll(i, p)
                                    toast("Séries atualizadas: $p")
                                },
                                onGoImport = { setTab(2) },
                                bottomBar = bottomBar,
                            )
                        }
                    }
                    composable("web/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        val ex = guide.exercises[id]
                        WebSearchScreen(
                            query = "${ex?.name ?: id} aparelho academia",
                            onImage = { uri ->
                                scope.launch {
                                    val ok = store.add(id, uri)
                                    toast(if (ok) "Imagem salva ✓" else "Não foi possível salvar a imagem")
                                }
                                nav.popBackStack()
                            },
                            onBack = { nav.popBackStack() },
                        )
                    }
                    composable(
                        "exercise/{id}?ficha={ficha}&item={item}",
                        arguments = listOf(
                            navArgument("id") { type = NavType.StringType },
                            navArgument("ficha") {
                                type = NavType.IntType
                                defaultValue = -1
                            },
                            navArgument("item") {
                                type = NavType.IntType
                                defaultValue = -1
                            },
                        ),
                    ) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        val ficha = entry.arguments?.getInt("ficha")?.takeIf { it >= 0 }
                        val item = entry.arguments?.getInt("item")?.takeIf { it >= 0 }
                        ExerciseScreen(
                            guide = guide,
                            exerciseId = id,
                            fichaIndex = ficha,
                            itemIndex = item,
                            photosOf = photosOf,
                            onAddPhoto = { exId, uri ->
                                scope.launch {
                                    val ok = store.add(exId, uri)
                                    toast(if (ok) "Foto salva ✓" else "Não foi possível salvar a foto")
                                }
                            },
                            onDeletePhoto = { exId, photo -> photo.path?.let { store.delete(exId, it) } },
                            onReplacePhoto = { exId, oldPath, uri ->
                                scope.launch {
                                    val ok = store.replace(exId, oldPath, uri)
                                    toast(if (ok) "Foto recortada ✓" else "Não foi possível salvar")
                                }
                            },
                            onSearchWeb = { exId -> nav.navigate("web/$exId") },
                            onEditPrescription = { f, i, p -> library.updatePrescription(f, i, p) },
                            // Anterior/próximo troca a tela sem empilhar
                            onOpen = { next, nextItem ->
                                nav.navigate("exercise/$next?ficha=${ficha ?: -1}&item=$nextItem") {
                                    popUpTo("exercise/{id}?ficha={ficha}&item={item}") { inclusive = true }
                                }
                            },
                            onBack = { nav.popBackStack() },
                        )
                    }
                }
            }
            }
        }
    }
}
