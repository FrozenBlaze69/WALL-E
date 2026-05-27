package fr.isen.valentin.wall_e.ble

import android.bluetooth.BluetoothDevice
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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
    val routeName: String = "",
    val routeDifficulty: String = "",
    val timerSeconds: Int = 0,
    val isTimerRunning: Boolean = false
)

class BleConnectionViewModel(
    private val repo: BleRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BleUiState())
    val uiState: StateFlow<BleUiState> = _uiState.asStateFlow()

    private var foundDevice: BluetoothDevice? = null
    private var trameToSend: ByteArray? = null
    private var targetName: String = ""
    private var retryCount = 0
    private val MAX_RETRIES = 5
    private var timerJob: Job? = null

    /**
     * Lance le flux complet : scan → connect → envoyer trame
     * targetName : nom BLE à scanner (ex: "WALL-E")
     * trame : la trame binaire complète du parcours
     */
    fun startRouteConnection(targetName: String, trame: ByteArray, routeName: String, routeDifficulty: String) {
        this.trameToSend = trame
        this.targetName = targetName
        this.retryCount = 0
        this.foundDevice = null

        _uiState.value = BleUiState(
            state = BleConnectionState.SCANNING,
            message = "Recherche de la prise host...",
            routeName = routeName,
            routeDifficulty = routeDifficulty
        )

        scanAndConnect()
    }

    private fun scanAndConnect() {
        foundDevice = null
        repo.startScan(targetName) { device, _ ->
            if (foundDevice == null) {
                foundDevice = device
                repo.stopScan()
                connectToDevice(device)
            }
        }
    }

    private fun connectToDevice(device: BluetoothDevice) {
        _uiState.value = _uiState.value.copy(
            state = BleConnectionState.CONNECTING,
            message = "Connexion à la prise..."
        )

        repo.connect(device) { event ->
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
                    if (_uiState.value.state == BleConnectionState.CONNECTING && retryCount < MAX_RETRIES) {
                        retryCount++
                        repo.disconnect()
                        foundDevice = null
                        _uiState.value = _uiState.value.copy(
                            message = "Connexion échouée, nouvelle tentative ($retryCount/$MAX_RETRIES)..."
                        )
                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                            scanAndConnect()
                        }, 1000)
                    } else {
                        _uiState.value = _uiState.value.copy(
                            state = BleConnectionState.ERROR,
                            message = "Connexion perdue"
                        )
                        stopTimer()
                    }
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

        repo.writeToCharacteristic(2, 0, byteArrayOf(0x90.toByte()))

        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            repo.writeToCharacteristic(2, 0, trame)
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
                0xAA -> startTimer()
                0x55 -> stopTimer()
            }
        }
    }

    private fun startTimer() {
        if (_uiState.value.isTimerRunning) return
        
        _uiState.value = _uiState.value.copy(isTimerRunning = true, timerSeconds = 0, message = "Chrono démarré !")
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _uiState.value = _uiState.value.copy(timerSeconds = _uiState.value.timerSeconds + 1)
            }
        }
    }

    private fun stopTimer() {
        _uiState.value = _uiState.value.copy(isTimerRunning = false, message = "Chrono arrêté !")
        timerJob?.cancel()
    }

    fun disconnect() {
        repo.stopScan()
        repo.disconnect()
        stopTimer()
        foundDevice = null
        trameToSend = null
        _uiState.value = BleUiState()
    }

    override fun onCleared() {
        super.onCleared()
        disconnect()
    }
}
