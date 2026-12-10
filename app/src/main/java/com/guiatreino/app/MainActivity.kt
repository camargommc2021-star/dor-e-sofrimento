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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.guiatreino.app.data.GuideLoader
import com.guiatreino.app.data.PhotoStore
import com.guiatreino.app.data.Settings
import com.guiatreino.app.ui.ExerciseScreen
import com.guiatreino.app.ui.GuiaTheme
import com.guiatreino.app.ui.HomeScreen
import com.guiatreino.app.ui.SearchScreen
import com.guiatreino.app.ui.WebSearchScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val guide = GuideLoader.load(this)
        val store = PhotoStore(applicationContext)
        val settings = Settings(applicationContext)

        setContent {
            GuiaTheme {
                val nav = rememberNavController()
                val scope = rememberCoroutineScope()
                val photoMap by store.photos.collectAsStateWithLifecycle()
                val photosOf = { ex: com.guiatreino.app.data.GuideExercise -> store.photosFor(ex, photoMap) }
                var selected by remember { mutableIntStateOf(settings.selectedFicha.coerceIn(0, guide.fichas.lastIndex)) }
                var tab by remember { mutableIntStateOf(settings.selectedTab.coerceIn(0, 1)) }

                NavHost(
                    navController = nav,
                    startDestination = "home",
                    enterTransition = { fadeIn() + slideInHorizontally { it / 12 } },
                    exitTransition = { fadeOut() },
                ) {
                    composable("home") {
                        HomeScreen(
                            guide = guide,
                            photosOf = photosOf,
                            tab = tab,
                            onTab = {
                                tab = it
                                settings.selectedTab = it
                            },
                            selected = selected,
                            onSelect = {
                                selected = it
                                settings.selectedFicha = it
                            },
                            onOpen = { id, ficha -> nav.navigate("exercise/$id?ficha=$ficha") },
                        )
                    }
                    composable("search") {
                        SearchScreen(
                            guide = guide,
                            photosOf = photosOf,
                            onOpen = { id -> nav.navigate("exercise/$id?ficha=-1") },
                            onBack = { nav.popBackStack() },
                        )
                    }
                    composable("web/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        val ex = guide.exercises[id]
                        WebSearchScreen(
                            query = "${ex?.name ?: id} aparelho academia",
                            onImage = { uri ->
                                scope.launch {
                                    val ok = store.add(id, uri)
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (ok) "Imagem salva ✓" else "Não foi possível salvar a imagem",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                                nav.popBackStack()
                            },
                            onBack = { nav.popBackStack() },
                        )
                    }
                    composable(
                        "exercise/{id}?ficha={ficha}",
                        arguments = listOf(
                            navArgument("id") { type = NavType.StringType },
                            navArgument("ficha") {
                                type = NavType.IntType
                                defaultValue = -1
                            },
                        ),
                    ) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        val ficha = entry.arguments?.getInt("ficha")?.takeIf { it >= 0 }
                        ExerciseScreen(
                            guide = guide,
                            exerciseId = id,
                            fichaIndex = ficha,
                            photosOf = photosOf,
                            onAddPhoto = { exId, uri ->
                                scope.launch {
                                    val ok = store.add(exId, uri)
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (ok) "Foto salva ✓" else "Não foi possível salvar a foto",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            onDeletePhoto = { exId, photo -> photo.path?.let { store.delete(exId, it) } },
                            onReplacePhoto = { exId, oldPath, uri ->
                                scope.launch {
                                    val ok = store.replace(exId, oldPath, uri)
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (ok) "Foto recortada ✓" else "Não foi possível salvar",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            onSearchWeb = { exId -> nav.navigate("web/$exId") },
                            // Anterior/próximo troca a tela sem empilhar
                            onOpen = { next ->
                                nav.navigate("exercise/$next?ficha=${ficha ?: -1}") {
                                    popUpTo("exercise/{id}?ficha={ficha}") { inclusive = true }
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
