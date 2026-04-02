package fr.isen.valentin.wall_e

import android.Manifest
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import fr.isen.valentin.wall_e.ble.BleConnectionViewModel
import fr.isen.valentin.wall_e.ble.BleRepository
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
    val context = LocalContext.current
    val bleRepo = remember { BleRepository(context) }
    val bleViewModel = remember { BleConnectionViewModel(bleRepo) }

    // Demander les permissions BLE au démarrage
    val blePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        blePermissionLauncher.launch(
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        )
    }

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
                },
                onRouteClick = { route ->
                    if (route.trame.isNotEmpty()) {
                        try {
                            // Nettoyer la trame (enlever espaces, mettre en minuscule)
                            val cleanTrame = route.trame.replace(" ", "").lowercase()
                            val trameBytes = cleanTrame.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

                            bleViewModel.startRouteConnection(
                                context = context,
                                targetName = "WALL-E",
                                trame = trameBytes,
                                routeName = route.nom
                            )
                            navController.navigate("ble_connect")
                        } catch (e: Exception) {
                            android.util.Log.e("WALL-E", "Trame invalide: '${route.trame}' - ${e.message}")
                        }
                    }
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

        // 5. PAGE CONNEXION BLE
        composable("ble_connect") {
            BleConnectScreen(
                viewModel = bleViewModel,
                onDone = {
                    // Pour l'instant, retour aux routes après envoi
                    navController.popBackStack()
                },
                onCancel = {
                    navController.popBackStack()
                }
            )
        }

        // 6. PAGE ADMIN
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