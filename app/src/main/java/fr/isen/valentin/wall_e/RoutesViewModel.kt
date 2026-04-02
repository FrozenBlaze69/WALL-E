package fr.isen.valentin.wall_e

import androidx.lifecycle.ViewModel
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ClimbingRoute(
    val id: String = "",
    val nom: String = "",
    val difficulte: String = "",
    val trame: String = ""  // Trame hex (ex: "0000001403303101303200303382")
)

class RoutesViewModel : ViewModel() {

    private val db = FirebaseFirestore.getInstance()

    private val _routes = MutableStateFlow<List<ClimbingRoute>>(emptyList())
    val routes: StateFlow<List<ClimbingRoute>> = _routes.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun fetchRoutes(salleName: String) {
        _isLoading.value = true
        _errorMessage.value = null

        // Nouveau chemin : salles/{salleName}/parcours
        db.collection("salles").document(salleName).collection("parcours")
            .get()
            .addOnSuccessListener { result ->
                val fetchedRoutes = result.documents.mapNotNull { doc ->
                    val nom = doc.getString("nom") ?: "Sans nom"
                    val difficulte = doc.getString("difficulté") ?: "Inconnue"
                    val trame = doc.getString("trame") ?: ""

                    ClimbingRoute(id = doc.id, nom = nom, difficulte = difficulte, trame = trame)
                }

                _routes.value = fetchedRoutes
                _isLoading.value = false
            }
            .addOnFailureListener { exception ->
                _errorMessage.value = "Erreur de connexion à la base : ${exception.message}"
                _isLoading.value = false
            }
    }
}
