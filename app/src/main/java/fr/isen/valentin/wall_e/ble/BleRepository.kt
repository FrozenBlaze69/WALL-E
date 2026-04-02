package fr.isen.valentin.wall_e.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import java.util.UUID

@SuppressLint("MissingPermission")
class BleRepository(context: Context) {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val bluetoothAdapter = bluetoothManager.adapter

    private var scanCallback: ScanCallback? = null
    private var gatt: BluetoothGatt? = null

    // UUID standard du CCCD (Client Characteristic Configuration Descriptor)
    private val CCCD_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    // --- SCAN ---

    fun startScan(targetName: String, onDeviceFound: (BluetoothDevice, Int) -> Unit) {
        val filter = ScanFilter.Builder().setDeviceName(targetName).build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                onDeviceFound(result.device, result.rssi)
            }
        }

        bluetoothAdapter?.bluetoothLeScanner?.startScan(listOf(filter), settings, scanCallback!!)
    }

    fun stopScan() {
        scanCallback?.let { bluetoothAdapter?.bluetoothLeScanner?.stopScan(it) }
        scanCallback = null
    }

    // --- CONNEXION GATT ---

    fun connect(device: BluetoothDevice, context: Context, onEvent: (GattEvent) -> Unit) {
        gatt = device.connectGatt(context, false, object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    onEvent(GattEvent.Connected)
                    gatt.discoverServices()
                } else {
                    onEvent(GattEvent.Disconnected)
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    onEvent(GattEvent.ServicesDiscovered(gatt.services))
                }
            }

            @Suppress("DEPRECATION")
            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                onEvent(GattEvent.Notification(characteristic.uuid, characteristic.value))
            }
        })
    }

    fun disconnect() {
        gatt?.disconnect()
        gatt?.close()
        gatt = null
    }

    // --- ÉCRITURE ---

    fun writeToCharacteristic(serviceIndex: Int, charIndex: Int, value: ByteArray) {
        val services = gatt?.services ?: return
        if (services.size > serviceIndex) {
            val characteristics = services[serviceIndex].characteristics
            if (characteristics.size > charIndex) {
                gatt?.writeCharacteristic(
                    characteristics[charIndex],
                    value,
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                )
            }
        }
    }

    // --- NOTIFICATIONS ---

    fun subscribeToNotification(serviceIndex: Int, charIndex: Int) {
        val services = gatt?.services ?: return
        if (services.size > serviceIndex) {
            val characteristics = services[serviceIndex].characteristics
            if (characteristics.size > charIndex) {
                val characteristic = characteristics[charIndex]
                gatt?.setCharacteristicNotification(characteristic, true)
                val descriptor = characteristic.getDescriptor(CCCD_UUID)
                descriptor?.let {
                    gatt?.writeDescriptor(it, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                }
            }
        }
    }
}
