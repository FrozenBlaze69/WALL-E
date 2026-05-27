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

    // Demander les permissions BLE au démarrage (Original)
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
        composable("login") {
            LoginScreen(
                onNavigateToHome = {
                    navController.navigate("scanner") { popUpTo("login") { inclusive = true } }
                },
                onNavigateToAdmin = { salleName ->
                    val salle = Uri.encode(salleName)
                    navController.navigate("admin/$salle") { popUpTo("login") { inclusive = true } }
                }
            )
        }

        composable("scanner") {
            QrScannerScreen(
                onQrScanned = { _ ->
                    val salle = Uri.encode("bloc session")
                    navController.navigate("routes/$salle")
                },
                onProfileClick = { navController.navigate("profile") }
            )
        }

        composable("routes/{salleName}") { backStackEntry ->
            val salleName = backStackEntry.arguments?.getString("salleName") ?: "bloc session"
            RoutesScreen(
                salleName = salleName,
                onBackClick = { navController.popBackStack() },
                onProfileClick = { navController.navigate("profile") },
                onRouteClick = { route ->
                    if (route.trame.isNotEmpty()) {
                        try {
                            val cleanTrame = route.trame.replace(" ", "").lowercase()
                            val trameBytes = cleanTrame.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

                            // RESTAURATION de votre logique host_id
                            var hostId = "01" 
                            if (trameBytes.size >= 7) {
                                val count = trameBytes[3].toInt() and 0xFF
                                for (i in 0 until count) {
                                    val offset = 4 + (i * 3)
                                    if (offset + 2 < trameBytes.size) {
                                        val config = trameBytes[offset + 2].toInt() and 0xFF
                                        if (config and 0x80 != 0) {
                                            hostId = String(trameBytes, offset, 2, Charsets.US_ASCII)
                                            break
                                        }
                                    }
                                }
                            }
                            val targetName = "WE-$hostId"

                            bleViewModel.startRouteConnection(
                                context = context, // Remis le context comme avant
                                targetName = targetName,
                                trame = trameBytes,
                                routeName = route.nom,
                                routeDifficulty = route.difficulte
                            )
                            navController.navigate("ble_connect")
                        } catch (e: Exception) {
                            android.util.Log.e("WALL-E", "Erreur trame: ${e.message}")
                        }
                    }
                }
            )
        }

        composable("profile") {
            ProfileScreen(
                onBackClick = { navController.popBackStack() },
                onLogout = { navController.navigate("login") { popUpTo(0) { inclusive = true } } }
            )
        }

        composable("ble_connect") {
            BleConnectScreen(
                viewModel = bleViewModel,
                onDone = {
                    navController.navigate("route_active") {
                        popUpTo("routes/{salleName}")
                    }
                },
                onCancel = { navController.popBackStack() }
            )
        }

        composable("route_active") {
            RouteActiveScreen(
                viewModel = bleViewModel,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable("admin/{salleName}") { backStackEntry ->
            val salleName = backStackEntry.arguments?.getString("salleName") ?: ""
            AdminScreen(
                salleName = salleName,
                onProfileClick = { navController.navigate("profile") }
            )
        }
    }
}
