package fr.isen.valentin.wall_e.ble

import android.bluetooth.BluetoothGattService
import java.util.UUID

sealed class GattEvent {
    object Connected : GattEvent()
    object Disconnected : GattEvent()
    data class ServicesDiscovered(val services: List<BluetoothGattService>) : GattEvent()
    data class CharacteristicRead(val uuid: UUID, val value: ByteArray) : GattEvent()
    data class Notification(val uuid: UUID, val value: ByteArray) : GattEvent()
}
