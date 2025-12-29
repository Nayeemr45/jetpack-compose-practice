package com.example.practicejetpackcompose

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.practicejetpackcompose.sampleProvisioning.ProvisionViewModel

@Composable
fun BleScanScreen(
    vm: ProvisionViewModel,
    onNext: () -> Unit
) {
    val ctx = LocalContext.current
    val s = vm.uiState

    val requiredPerms = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
    }

    var hasPerms by remember { mutableStateOf(false) }
    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasPerms = requiredPerms.all { result[it] == true }
    }

    LaunchedEffect(Unit) {
        // Try request once on entry
        permLauncher.launch(requiredPerms)
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {

        Text("BLE Provisioning (Add Device)", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))

        if (!hasPerms) {
            Text("Grant BLE permissions to scan/connect.")
            Spacer(Modifier.height(8.dp))
            Button(onClick = { permLauncher.launch(requiredPerms) }) {
                Text("Grant permissions")
            }
            return@Column
        }

        OutlinedTextField(
            value = s.prefix,
            onValueChange = vm::setPrefix,
            label = { Text("Device name prefix") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = s.pop,
            onValueChange = vm::setPop,
            label = { Text("Proof of Possession (PoP) (optional)") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.startBleScan(ctx) }, enabled = !s.isBleScanning) {
                Text("Start scan")
            }
            OutlinedButton(onClick = { vm.stopBleScan() }, enabled = s.isBleScanning) {
                Text("Stop")
            }
        }

        s.message?.let {
            Spacer(Modifier.height(8.dp))
            Text(it)
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(Modifier.height(12.dp))

        Text("Found devices: ${s.bleDevices.size}")

        LazyColumn(Modifier.fillMaxWidth()) {
            items(s.bleDevices, key = { it.address }) { item ->
                ListItem(
                    headlineContent = { Text(item.deviceName) },
                    supportingContent = {
                        Text("addr=${item.address}\nsvcUuid=${item.primaryServiceUuid ?: "null"}")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            vm.connectToSelectedDevice(ctx, item)
                            onNext()
                        }
                )
                HorizontalDivider()
            }
        }
    }
}
