package fr.isen.valentin.wall_e

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Résultat de la vérification admin
data class AdminResult(
    val isAdmin: Boolean,
    val salleName: String = ""
)

class LoginViewModel : ViewModel() {

    // --- Services Firebase ---
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    // --- États de l'UI ---
    private val _email = MutableStateFlow("")
    val email: StateFlow<String> = _email.asStateFlow()

    private val _password = MutableStateFlow("")
    val password: StateFlow<String> = _password.asStateFlow()

    private val _confirmPassword = MutableStateFlow("")
    val confirmPassword: StateFlow<String> = _confirmPassword.asStateFlow()

    private val _message = MutableStateFlow("")
    val message: StateFlow<String> = _message.asStateFlow()

    // --- Actions de saisie ---
    fun onEmailChange(newEmail: String) { _email.value = newEmail }
    fun onPasswordChange(newPassword: String) { _password.value = newPassword }
    fun onConfirmPasswordChange(newPassword: String) { _confirmPassword.value = newPassword }

    // --- Vérification admin ---
    // On liste les salles, puis on cherche l'UID dans {salle}/admins/{uid}
    private fun checkIfAdmin(uid: String, onResult: (AdminResult) -> Unit) {
        android.util.Log.d("WALL-E", "checkIfAdmin: uid='$uid'")
        db.collection("salles")
            .get()
            .addOnSuccessListener { sallesResult ->
                val salles = sallesResult.documents.map { it.id }
                android.util.Log.d("WALL-E", "Salles trouvées: $salles")
                if (salles.isEmpty()) {
                    android.util.Log.d("WALL-E", "Aucune salle trouvée !")
                    onResult(AdminResult(isAdmin = false))
                    return@addOnSuccessListener
                }
                // Checker chaque salle
                var checked = 0
                var found = false
                for (salle in salles) {
                    val path = "salles/$salle/admins/$uid"
                    android.util.Log.d("WALL-E", "Checking path: $path")
                    db.collection("salles").document(salle)
                        .collection("admins").document(uid)
                        .get()
                        .addOnSuccessListener { doc ->
                            checked++
                            android.util.Log.d("WALL-E", "Doc $path exists=${doc.exists()}, data=${doc.data}")
                            if (doc.exists() && !found) {
                                found = true
                                onResult(AdminResult(isAdmin = true, salleName = salle))
                            } else if (checked == salles.size && !found) {
                                onResult(AdminResult(isAdmin = false))
                            }
                        }
                        .addOnFailureListener { e ->
                            checked++
                            android.util.Log.e("WALL-E", "ERREUR $path: ${e.message}")
                            if (checked == salles.size && !found) {
                                onResult(AdminResult(isAdmin = false))
                            }
                        }
                }
            }
            .addOnFailureListener {
                onResult(AdminResult(isAdmin = false))
            }
    }

    // --- Logique d'authentification ---

    fun login(onSuccess: () -> Unit, onAdminSuccess: (String) -> Unit) {
        val currentEmail = _email.value
        val currentPassword = _password.value

        if (currentEmail.isBlank() || currentPassword.isBlank()) {
            _message.value = "Veuillez remplir tous les champs."
            return
        }

        _message.value = "Connexion en cours..."

        auth.signInWithEmailAndPassword(currentEmail, currentPassword)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    _message.value = "Vérification du profil..."
                    val uid = auth.currentUser?.uid ?: ""
                    checkIfAdmin(uid) { adminResult ->
                        if (adminResult.isAdmin) {
                            _message.value = "Connexion admin réussie !"
                            onAdminSuccess(adminResult.salleName)
                        } else {
                            _message.value = "Connexion réussie !"
                            onSuccess()
                        }
                    }
                } else {
                    _message.value = "Erreur : ${task.exception?.message}"
                }
            }
    }

    fun signUp(onSuccess: () -> Unit) {
        val currentEmail = _email.value
        val currentPassword = _password.value
        val currentConfirm = _confirmPassword.value

        if (currentEmail.isBlank() || currentPassword.isBlank() || currentConfirm.isBlank()) {
            _message.value = "Veuillez remplir tous les champs."
            return
        }

        if (currentPassword != currentConfirm) {
            _message.value = "Les mots de passe ne correspondent pas."
            return
        }

        if (currentPassword.length < 6) {
            _message.value = "Le mot de passe doit faire au moins 6 caractères."
            return
        }

        _message.value = "Création du compte..."

        auth.createUserWithEmailAndPassword(currentEmail, currentPassword)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val userId = task.result?.user?.uid
                    if (userId != null) {
                        // Création du profil dans Firestore (comme l'a fait ton collègue)
                        val userProfile = hashMapOf("id" to userId, "email" to currentEmail, "role" to "grimpeur")
                        db.collection("users").document(userId).set(userProfile)
                            .addOnSuccessListener {
                                _message.value = "Compte créé avec succès !"
                                onSuccess()
                            }
                            .addOnFailureListener { e ->
                                _message.value = "Compte créé, mais erreur de profil : ${e.message}"
                            }
                    }
                } else {
                    _message.value = "❌ Erreur : ${task.exception?.message}"
                }
            }
    }
}