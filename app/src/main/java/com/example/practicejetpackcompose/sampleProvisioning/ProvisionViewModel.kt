package com.example.practicejetpackcompose.sampleProvisioning

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothDevice
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresPermission
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.espressif.provisioning.ESPConstants
import com.espressif.provisioning.ESPProvisionManager
import com.espressif.provisioning.WiFiAccessPoint
import com.espressif.provisioning.listeners.ProvisionListener
import com.espressif.provisioning.listeners.WiFiScanListener
import com.espressif.provisioning.ESPConstants.ProvisionFailureReason
import com.espressif.provisioning.listeners.ResponseListener

data class BleDeviceItem(
    val deviceName: String,
    val address: String,
    val device: BluetoothDevice,
    val primaryServiceUuid: String? // from ScanResult
)

enum class ConnectionState { Idle, Connecting, Connected, Failed }

sealed interface ProvisionStep {
    data object Idle : ProvisionStep
    data object CreatingSession : ProvisionStep
    data object SendingWifiConfig : ProvisionStep
    data object ApplyingWifiConfig : ProvisionStep
    data object Success : ProvisionStep
    data class Failed(val reason: String) : ProvisionStep
}

data class ProvisionUiState(
    val prefix: String = "PROV_",
    val pop: String = "",

    val isBleScanning: Boolean = false,
    val bleDevices: List<BleDeviceItem> = emptyList(),
    val selectedBle: BleDeviceItem? = null,

    val connectionState: ConnectionState = ConnectionState.Idle,

    val isWifiScanning: Boolean = false,
    val wifiList: List<WiFiAccessPoint> = emptyList(),
    val selectedSsid: String = "",

    val provisionStep: ProvisionStep = ProvisionStep.Idle,
    val message: String? = null,

     val deviceCapabilities:  ArrayList<String?>? = arrayListOf()
)

class ProvisionViewModel : ViewModel() {

    var uiState by mutableStateOf(ProvisionUiState())
        private set

    private val mainHandler = Handler(Looper.getMainLooper())

    private var bleScanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null

    // Espressif provisioning
    private lateinit var espProvisionManager: ESPProvisionManager
    private var espDevice = null as com.espressif.provisioning.ESPDevice?

    fun setPrefix(prefix: String) {
        uiState = uiState.copy(prefix = prefix)
    }

    fun setPop(pop: String) {
        uiState = uiState.copy(pop = pop)
    }

    fun setSelectedSsid(ssid: String) {
        uiState = uiState.copy(selectedSsid = ssid)
    }

    // ---------- BLE scan (phone side) ----------
    fun startBleScan(context: Context, scanMs: Long = 10_000L) {
        stopBleScan()

        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter: BluetoothAdapter = btManager.adapter ?: run {
            uiState = uiState.copy(message = "Bluetooth not supported on this device.")
            return
        }

        if (!adapter.isEnabled) {
            uiState = uiState.copy(message = "Bluetooth is OFF. Turn it ON and retry.")
            return
        }

        val scanner = adapter.bluetoothLeScanner ?: run {
            uiState = uiState.copy(message = "BLE scanner unavailable.")
            return
        }

        bleScanner = scanner
        uiState = uiState.copy(
            isBleScanning = true,
            bleDevices = emptyList(),
            message = "Scanning BLE devices..."
        )

        val prefix = uiState.prefix

        val cb = object : ScanCallback() {
            @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val device = result.device ?: return

                val name = device.name
                    ?: result.scanRecord?.deviceName
                    ?: "Unknown"

                if (!name.startsWith(prefix)) return

                val primaryUuid = result.scanRecord
                    ?.serviceUuids
                    ?.firstOrNull()
                    ?.uuid
                    ?.toString()

                val item = BleDeviceItem(
                    deviceName = name,
                    address = device.address ?: "",
                    device = device,
                    primaryServiceUuid = primaryUuid,
                )

                // de-dupe by address
                val current = uiState.bleDevices
                if (current.any { it.address == item.address }) return
                uiState = uiState.copy(bleDevices = current + item)
            }

            override fun onScanFailed(errorCode: Int) {
                uiState = uiState.copy(
                    isBleScanning = false,
                    message = "BLE scan failed: $errorCode"
                )
            }
        }

        scanCallback = cb
        scanner.startScan(cb)

        // auto-stop
        mainHandler.postDelayed({ stopBleScan() }, scanMs)
    }

    fun stopBleScan() {
        val scanner = bleScanner
        val cb = scanCallback
        if (scanner != null && cb != null) {
            runCatching { scanner.stopScan(cb) }
        }
        bleScanner = null
        scanCallback = null

        if (uiState.isBleScanning) {
            uiState = uiState.copy(isBleScanning = false, message = "Scan stopped.")
        }
    }

    // ---------- Connect (Espressif) ----------
    fun connectToSelectedDevice(context: Context, item: BleDeviceItem) {

        stopBleScan()

        val uuid = item.primaryServiceUuid
        if (uuid.isNullOrBlank()) {
            uiState = uiState.copy(
                selectedBle = item,
                connectionState = ConnectionState.Failed,
                message = "No primary service UUID in advertisement. You may need to hardcode the provisioning service UUID."
            )
            return
        }
        //        print uuid



        uiState = uiState.copy(
            selectedBle = item,
            connectionState = ConnectionState.Connecting,
            message = "Connecting to ${item.deviceName}..."
        )

        val appCtx = context.applicationContext

        val pm = ESPProvisionManager.getInstance(appCtx)
        espProvisionManager = pm

        // Choose the security that matches your firmware:
        // SECURITY_1 is common (PoP), SECURITY_0 is no security.
        pm.createESPDevice(
            ESPConstants.TransportType.TRANSPORT_BLE,
            ESPConstants.SecurityType.SECURITY_2
        )

        val dev = pm.espDevice
        espDevice = dev

        // Set Proof of Possession if your device expects it.
//        dev.proofOfPossession = "abcd1234";
//        dev.proofOfPossession = uiState.pop
//        dev.setP
        espProvisionManager.espDevice.proofOfPossession = "abcd1234"


        // Connect (primary service UUID from ScanResult)
        // connectBLEDevice(BluetoothDevice, String primaryServiceUuid)
        espProvisionManager.espDevice.connectBLEDevice(item.device, uuid)
        Handler(Looper.getMainLooper()).postDelayed({
        }, 20000)
    }

    fun createSession() {
        espProvisionManager.espDevice.proofOfPossession = "abcd1234"
        espProvisionManager.espDevice.userName = "wifiprov"

        espProvisionManager.espDevice.initSession(object : ResponseListener {
            override fun onSuccess(returnData: ByteArray?) {
                uiState = uiState.copy(
                    connectionState = ConnectionState.Connected,
                    message = "Session established"
                )
            }

            override fun onFailure(e: Exception?) {
                uiState = uiState.copy(
                    connectionState = ConnectionState.Failed,
                    message = "Session failed: ${e?.message}"
                )
            }
        })
    }

    // ---------- Scan Wi‑Fi networks (from ESP device) ----------
    fun scanWifiNetworks() {
        val dev = espDevice ?: run {
            uiState = uiState.copy(message = "No ESP device. Connect first.")
            return
        }

        uiState = uiState.copy(isWifiScanning = true, wifiList = emptyList(), message = "Scanning Wi‑Fi networks...")

        espProvisionManager.espDevice.scanNetworks(object : WiFiScanListener {
            override fun onWifiListReceived(wifiList: ArrayList<WiFiAccessPoint>) {
                uiState = uiState.copy(
                    isWifiScanning = false,
                    wifiList = wifiList,
                    message = "Found ${wifiList.size} networks."
                )
            }

            override fun onWiFiScanFailed(e: Exception) {
                uiState = uiState.copy(
                    isWifiScanning = false,
                    message = "Wi‑Fi scan failed: ${e.message ?: e::class.java.simpleName}"
                )
            }
        })
    }

    // ---------- Provision ----------
    fun provisionSelectedNetwork(passphrase: String) {
        val dev = espDevice ?: run {
            uiState = uiState.copy(message = "No ESP device. Connect first.")
            return
        }

        val ssid = uiState.selectedSsid.trim()
        if (ssid.isEmpty()) {
            uiState = uiState.copy(message = "Select or enter an SSID first.")
            return
        }

        uiState = uiState.copy(
            provisionStep = ProvisionStep.CreatingSession,
            message = "Provisioning started..."
        )

        // provision(ssid, passphrase, ProvisionListener)
        dev.provision(ssid, passphrase, object : ProvisionListener {

            override fun createSessionFailed(e: Exception) {
                uiState = uiState.copy(
                    provisionStep = ProvisionStep.Failed("Create session failed: ${e.message}"),
                    message = "Create session failed."
                )
            }

            override fun wifiConfigSent() {
                uiState = uiState.copy(
                    provisionStep = ProvisionStep.SendingWifiConfig,
                    message = "Wi‑Fi config sent."
                )
            }

            override fun wifiConfigFailed(e: Exception) {
                uiState = uiState.copy(
                    provisionStep = ProvisionStep.Failed("Wi‑Fi config failed: ${e.message}"),
                    message = "Wi‑Fi config failed."
                )
            }

            override fun wifiConfigApplied() {
                uiState = uiState.copy(
                    provisionStep = ProvisionStep.ApplyingWifiConfig,
                    message = "Wi‑Fi config applied."
                )
            }

            override fun wifiConfigApplyFailed(e: Exception) {
                uiState = uiState.copy(
                    provisionStep = ProvisionStep.Failed("Apply failed: ${e.message}"),
                    message = "Wi‑Fi config apply failed."
                )
            }

            override fun provisioningFailedFromDevice(failureReason: ProvisionFailureReason) {
                val msg = when (failureReason) {
                    ProvisionFailureReason.AUTH_FAILED -> "Auth failed (wrong password)."
                    ProvisionFailureReason.NETWORK_NOT_FOUND -> "Network not found."
                    ProvisionFailureReason.DEVICE_DISCONNECTED -> "Device disconnected."
                    ProvisionFailureReason.UNKNOWN -> "Unknown device error."
                }
                uiState = uiState.copy(
                    provisionStep = ProvisionStep.Failed(msg),
                    message = "Provisioning failed: $msg"
                )
            }

            override fun deviceProvisioningSuccess() {
                uiState = uiState.copy(
                    provisionStep = ProvisionStep.Success,
                    message = "Provisioning SUCCESS ✅"
                )
            }

            override fun onProvisioningFailed(e: Exception) {
                uiState = uiState.copy(
                    provisionStep = ProvisionStep.Failed("Provisioning failed: ${e.message}"),
                    message = "Provisioning failed."
                )
            }
        })
    }

    override fun onCleared() {
        stopBleScan()
        mainHandler.removeCallbacksAndMessages(null)
        super.onCleared()
    }
}
