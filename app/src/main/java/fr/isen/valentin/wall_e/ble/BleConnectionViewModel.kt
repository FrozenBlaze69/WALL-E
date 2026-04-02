package fr.isen.valentin.wall_e.ble

import android.bluetooth.BluetoothDevice
import android.content.Context
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BleConnectionState {
    IDLE,
    SCANNING,
    CONNECTING,
    SENDING,
    DONE,
    ERROR
}

data class BleUiState(
    val state: BleConnectionState = BleConnectionState.IDLE,
    val message: String = "",
    val routeName: String = ""
)

class BleConnectionViewModel(
    private val repo: BleRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BleUiState())
    val uiState: StateFlow<BleUiState> = _uiState.asStateFlow()

    private var foundDevice: BluetoothDevice? = null
    private var context: Context? = null
    private var trameToSend: ByteArray? = null

    /**
     * Lance le flux complet : scan → connect → envoyer trame
     * targetName : nom BLE à scanner (ex: "WALL-E")
     * trame : la trame binaire complète du parcours
     */
    fun startRouteConnection(context: Context, targetName: String, trame: ByteArray, routeName: String) {
        this.context = context
        this.trameToSend = trame

        _uiState.value = BleUiState(
            state = BleConnectionState.SCANNING,
            message = "Recherche de la prise host...",
            routeName = routeName
        )

        repo.startScan(targetName) { device, _ ->
            // Dès qu'on trouve le device, on arrête le scan et on se connecte
            if (foundDevice == null) {
                foundDevice = device
                repo.stopScan()
                connectToDevice(device)
            }
        }
    }

    private fun connectToDevice(device: BluetoothDevice) {
        val ctx = context ?: return

        _uiState.value = _uiState.value.copy(
            state = BleConnectionState.CONNECTING,
            message = "Connexion à la prise..."
        )

        repo.connect(device, ctx) { event ->
            when (event) {
                is GattEvent.Connected -> {
                    _uiState.value = _uiState.value.copy(
                        message = "Connecté, découverte des services..."
                    )
                }
                is GattEvent.ServicesDiscovered -> {
                    sendTrame()
                }
                is GattEvent.Disconnected -> {
                    _uiState.value = _uiState.value.copy(
                        state = BleConnectionState.ERROR,
                        message = "Connexion perdue"
                    )
                }
                is GattEvent.Notification -> {
                    handleNotification(event)
                }
                else -> {}
            }
        }
    }

    private fun sendTrame() {
        val trame = trameToSend ?: return

        _uiState.value = _uiState.value.copy(
            state = BleConnectionState.SENDING,
            message = "Envoi du parcours..."
        )

        // Service 2, Characteristic 0 = écriture P2P (comme dans BLEapp)
        // Étape 1 : envoyer 0x90 (commande début de trame)
        repo.writeToCharacteristic(2, 0, byteArrayOf(0x90.toByte()))

        // Étape 2 : envoyer la trame après un court délai (laisser la STM32 se préparer)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            repo.writeToCharacteristic(2, 0, trame)

            // S'abonner aux notifications (bouton/chrono)
            repo.subscribeToNotification(2, 1)

            _uiState.value = _uiState.value.copy(
                state = BleConnectionState.DONE,
                message = "Parcours envoyé !"
            )
        }, 200)
    }

    private fun handleNotification(event: GattEvent.Notification) {
        if (event.value.isNotEmpty()) {
            val value = event.value[0].toInt() and 0xFF
            when (value) {
                0xAA -> {
                    _uiState.value = _uiState.value.copy(message = "Chrono démarré !")
                }
                0x55 -> {
                    _uiState.value = _uiState.value.copy(message = "Chrono arrêté !")
                }
            }
        }
    }

    fun disconnect() {
        repo.stopScan()
        repo.disconnect()
        foundDevice = null
        trameToSend = null
        _uiState.value = BleUiState()
    }

    override fun onCleared() {
        super.onCleared()
        disconnect()
    }
}
