package com.example.practicejetpackcompose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.practicejetpackcompose.sampleProvisioning.ProvisionViewModel

@Composable
fun PopScreen(
    vm: ProvisionViewModel,
    onNext: () -> Unit,
) {
    val s = vm.uiState

    Column(Modifier.fillMaxSize().padding(16.dp)) {

        Button(onClick = {
            vm.createSession()
            onNext() }, enabled = !s.isWifiScanning) {
            Text("Create Session")
        }
    }
}