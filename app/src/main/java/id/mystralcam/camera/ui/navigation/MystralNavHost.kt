package id.mystralcam.camera.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.mystralcam.camera.ui.camera.CameraScreen
import id.mystralcam.camera.ui.gallery.GalleryScreen
import id.mystralcam.camera.ui.processing.ProcessingScreen
import id.mystralcam.camera.ui.settings.SettingsScreen
import id.mystralcam.camera.ui.viewer.ViewerScreen

object Routes {
    const val CAMERA = "camera"
    const val GALLERY = "gallery"
    const val SETTINGS = "settings"
    const val PROCESSING = "processing"
    const val VIEWER = "viewer/{id}"
    fun viewer(id: Long) = "viewer/$id"
}

@Composable
fun MystralNavHost() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.CAMERA) {
        composable(Routes.CAMERA) {
            CameraScreen(
                onOpenGallery = { nav.navigate(Routes.GALLERY) },
                onOpenViewer = { id -> nav.navigate(Routes.viewer(id)) },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.GALLERY) {
            GalleryScreen(
                onBack = { nav.popBackStack() },
                onOpen = { id -> nav.navigate(Routes.viewer(id)) },
            )
        }
        composable(Routes.VIEWER, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
            ViewerScreen(
                onBack = { nav.popBackStack() },
                onOpenGallery = { nav.navigate(Routes.GALLERY) },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { nav.popBackStack() },
                onOpenProcessing = { nav.navigate(Routes.PROCESSING) },
            )
        }
        composable(Routes.PROCESSING) {
            ProcessingScreen(
                onBack = { nav.popBackStack() },
                onOpen = { id -> nav.navigate(Routes.viewer(id)) },
            )
        }
    }
}
