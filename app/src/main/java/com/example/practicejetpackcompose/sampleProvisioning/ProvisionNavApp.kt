package com.example.practicejetpackcompose

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

private object Routes {
    const val BLE = "ble"
    const val WIFI = "wifi"
    const val PROVISION = "provision"
}

@Composable
fun ProvisionNavApp(vm: ProvisionViewModel) {
    val nav = rememberNavController()

    NavHost(navController = nav, startDestination = Routes.BLE) {

        composable(Routes.BLE) {
            BleScanScreen(
                vm = vm,
                onNext = { nav.navigate(Routes.WIFI) }
            )
        }

        composable(Routes.WIFI) {
            WifiScanScreen(
                vm = vm,
                onNext = { nav.navigate(Routes.PROVISION) },
                onBack = { nav.popBackStack() }
            )
        }

        composable(Routes.PROVISION) {
            ProvisionScreen(
                vm = vm,
                onDone = {
                    nav.popBackStack(Routes.BLE, inclusive = false)
                }
            )
        }
    }
}
