package fr.isen.valentin.wall_e

import androidx.lifecycle.ViewModel
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AdminViewModel : ViewModel() {

    private val db = FirebaseFirestore.getInstance()

    private val _parcours = MutableStateFlow<List<ClimbingRoute>>(emptyList())
    val parcours: StateFlow<List<ClimbingRoute>> = _parcours.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun fetchParcours(salleName: String) {
        _isLoading.value = true
        db.collection("salles").document(salleName).collection("parcours")
            .get()
            .addOnSuccessListener { result ->
                _parcours.value = result.documents.mapNotNull { doc ->
                    ClimbingRoute(
                        id = doc.id,
                        nom = doc.getString("nom") ?: "Sans nom",
                        difficulte = doc.getString("difficulté") ?: "Inconnue",
                        trame = doc.getString("trame") ?: ""
                    )
                }
                _isLoading.value = false
            }
            .addOnFailureListener { e ->
                _message.value = "Erreur : ${e.message}"
                _isLoading.value = false
            }
    }

    fun addParcours(salleName: String, nom: String, difficulte: String, trame: String = "") {
        if (nom.isBlank() || difficulte.isBlank()) {
            _message.value = "Veuillez remplir tous les champs."
            return
        }

        val data = hashMapOf("nom" to nom, "difficulté" to difficulte, "trame" to trame)
        db.collection("salles").document(salleName).collection("parcours")
            .add(data)
            .addOnSuccessListener {
                _message.value = "Parcours ajouté !"
                fetchParcours(salleName)
            }
            .addOnFailureListener { e ->
                _message.value = "Erreur : ${e.message}"
            }
    }

    fun deleteParcours(salleName: String, parcoursId: String) {
        db.collection("salles").document(salleName).collection("parcours")
            .document(parcoursId)
            .delete()
            .addOnSuccessListener {
                _message.value = "Parcours supprimé."
                fetchParcours(salleName)
            }
            .addOnFailureListener { e ->
                _message.value = "Erreur : ${e.message}"
            }
    }

    fun clearMessage() {
        _message.value = null
    }
}
