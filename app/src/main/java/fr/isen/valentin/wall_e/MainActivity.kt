package fr.isen.valentin.wall_e

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import fr.isen.valentin.wall_e.ui.theme.WALLETheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WALLETheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ClimbingAppNavigation()
                }
            }
        }
    }
}

@Composable
fun ClimbingAppNavigation() {
    val navController = rememberNavController()

    // Le NavHost contient toutes nos pages comme un livre
    NavHost(navController = navController, startDestination = "login") {

        // 1. PAGE DE CONNEXION
        composable("login") {
            LoginScreen(
                onNavigateToHome = {
                    navController.navigate("scanner") {
                        popUpTo("login") { inclusive = true }
                    }
                },
                onNavigateToAdmin = { salleName ->
                    val salle = Uri.encode(salleName)
                    navController.navigate("admin/$salle") {
                        popUpTo("login") { inclusive = true }
                    }
                }
            )
        }

        // 2. PAGE DU SCANNER
        composable("scanner") {
            QrScannerScreen(
                onQrScanned = { _ ->
                    val salle = Uri.encode("bloc session")
                    navController.navigate("routes/$salle")
                },
                onProfileClick = {
                    navController.navigate("profile")
                }
            )
        }

        // 3. PAGE DES VOIES (Routes)
        composable("routes/{salleName}") { backStackEntry ->
            val salleName = backStackEntry.arguments?.getString("salleName") ?: "bloc session"
            RoutesScreen(
                salleName = salleName,
                onBackClick = {
                    navController.popBackStack()
                },
                onProfileClick = {
                    navController.navigate("profile")
                }
            )
        }

        // 4. PAGE PROFIL
        composable("profile") {
            ProfileScreen(
                onBackClick = {
                    navController.popBackStack()
                },
                onLogout = {
                    navController.navigate("login") {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        // 5. PAGE ADMIN
        composable("admin/{salleName}") { backStackEntry ->
            val salleName = backStackEntry.arguments?.getString("salleName") ?: ""
            AdminScreen(
                salleName = salleName,
                onProfileClick = {
                    navController.navigate("profile")
                }
            )
        }
    }
}