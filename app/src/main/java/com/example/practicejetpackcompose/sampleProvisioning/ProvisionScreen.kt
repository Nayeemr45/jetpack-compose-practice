package com.example.practicejetpackcompose

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.practicejetpackcompose.sampleProvisioning.ProvisionViewModel

@Composable
fun ProvisionScreen(
    vm: ProvisionViewModel,
    onDone: () -> Unit
) {
    val s = vm.uiState

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Provisioning", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))

        Text("SSID: ${s.selectedSsid.ifBlank { "(none)" }}")
        Spacer(Modifier.height(8.dp))

        Text("Step: ${s.provisionStep}")
        s.message?.let { Text(it) }

        Spacer(Modifier.height(24.dp))

        Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
            Text("Done / Back to start")
        }
    }
}
