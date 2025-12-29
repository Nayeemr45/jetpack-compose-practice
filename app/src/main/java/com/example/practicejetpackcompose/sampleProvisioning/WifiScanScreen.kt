package com.example.practicejetpackcompose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.espressif.provisioning.WiFiAccessPoint
import com.example.practicejetpackcompose.sampleProvisioning.ProvisionViewModel

@Composable
fun WifiScanScreen(
    vm: ProvisionViewModel,
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    val s = vm.uiState

    var manualSsid by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }

    fun apToSsid(ap: WiFiAccessPoint): String {
        // Reflection-based getter to avoid compile-time dependence on WiFiAccessPoint API details.
        val candidates = listOf("getWifiName", "getSsid", "getSSID")
        for (mName in candidates) {
            val ssid = runCatching {
                ap.javaClass.getMethod(mName).invoke(ap) as? String
            }.getOrNull()
            if (!ssid.isNullOrBlank()) return ssid
        }
        return ap.toString()
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {


        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBack) { Text("Back") }
            Button(onClick = { vm.scanWifiNetworks() }, enabled = !s.isWifiScanning) {
                Text("Scan networks")
            }
        }
        Text(
            text = s.deviceCapabilities?.joinToString(", ") ?: "No capabilities"
        )

        s.message?.let {
            Spacer(Modifier.height(8.dp))
            Text(it)
        }

        Spacer(Modifier.height(12.dp))

        Text("Networks visible to ESP: ${s.wifiList.size}")
        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = true)) {
            items(s.wifiList) { ap ->
                val ssid = apToSsid(ap)
                ListItem(
                    headlineContent = { Text(ssid) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            vm.setSelectedSsid(ssid)
                            manualSsid = ssid

                        }
                )
                HorizontalDivider()
            }
        }

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = manualSsid,
            onValueChange = {
                manualSsid = it
                vm.setSelectedSsid(it)
            },
            label = { Text("SSID") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = pass,
            onValueChange = { pass = it },
            label = { Text("Wi‑Fi password") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = {
                vm.provisionSelectedNetwork(passphrase = pass)
                onNext()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Provision")
        }
    }
}
