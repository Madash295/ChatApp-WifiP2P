package com.madash.practice

import android.Manifest
import android.content.Context
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.net.wifi.WpsInfo
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.madash.practice.WifiDirect.WifiDirectBroadCastReceiver
import com.madash.practice.WifiDirect.WifiDirectActionListner
import com.madash.practice.WifiDirect.intentfilter
import com.madash.practice.ui.theme.PracticeTheme

class MainActivity : ComponentActivity() {

    private lateinit var wifiP2pManager: WifiP2pManager
    private lateinit var wifiP2pChannel: WifiP2pManager.Channel
    private lateinit var receiver: WifiDirectBroadCastReceiver

    private val peers = mutableStateListOf<WifiP2pDevice>()

    // 🔹 Track connection status for UI
    private var connectionStatus by mutableStateOf("Disconnected")

    private val permissionList = buildList {
        add(Manifest.permission.INTERNET)
        add(Manifest.permission.ACCESS_WIFI_STATE)
        add(Manifest.permission.CHANGE_WIFI_STATE)
        add(Manifest.permission.ACCESS_NETWORK_STATE)
        add(Manifest.permission.CHANGE_NETWORK_STATE)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }.toTypedArray()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.all { it.value }) {
            Log.d("MainActivity", "All permissions granted")
        } else {
            Log.d("MainActivity", "Some permissions denied")
            Toast.makeText(this, "Permissions required for app functionality", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        wifiP2pManager = getSystemService(Context.WIFI_P2P_SERVICE) as WifiP2pManager
        wifiP2pChannel = wifiP2pManager.initialize(this, mainLooper, null)

        receiver = WifiDirectBroadCastReceiver(
            wifiP2pManager,
            wifiP2pChannel,
            object : WifiDirectActionListner {
                override fun wifiP2pEnabled(isEnabled: Boolean) {
                    Log.d("MainActivity", "WiFi Direct enabled: $isEnabled")
                }

                override fun onConnectionInfoAvailable(wifiP2pInfo: WifiP2pInfo) {
                    connectionStatus = if (wifiP2pInfo.groupFormed) {
                        if (wifiP2pInfo.isGroupOwner) {
                            "Connected (Group Owner)"
                        } else {
                            "Connected (Client)"
                        }
                    } else {
                        "Disconnected"
                    }
                    Log.d("MainActivity", "Connection info: $wifiP2pInfo")
                }

                override fun onDisconnection() {
                    connectionStatus = "Disconnected"
                    Log.d("MainActivity", "Disconnected")
                }

                override fun onSelfDeviceAvailable(device: WifiP2pDevice) {
                    Log.d("MainActivity", "This device: ${device.deviceName}")
                }

                override fun onPeersAvailable(devices: List<WifiP2pDevice>) {
                    peers.clear()
                    peers.addAll(devices)
                    Log.d("MainActivity", "Peers updated: ${devices.map { it.deviceName }}")
                }

                override fun onChannelDisconnected() {
                    connectionStatus = "Channel disconnected"
                    Log.d("MainActivity", "Channel disconnected")
                }
            }
        )

        requestPermissionLauncher.launch(permissionList)

        enableEdgeToEdge()
        setContent {
            PracticeTheme {
                ChooseConnection(
                    peers = peers,
                    connectionStatus = connectionStatus,
                    onCreateClicked = { createConnection() },
                    onJoinClicked = { joinConnection() },
                    onPeerSelected = { device -> connectToDevice(device) }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        registerReceiver(receiver, intentfilter.getIntentFilter())
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(receiver)
    }

    private fun createConnection() {
        wifiP2pManager.createGroup(wifiP2pChannel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                connectionStatus = "Group created (Hosting)"
                Log.d("MainActivity", "Group created successfully")
            }

            override fun onFailure(reason: Int) {
                connectionStatus = "Failed to create group ($reason)"
                Log.e("MainActivity", "Failed to create group: $reason")
            }
        })
    }

    private fun joinConnection() {
        wifiP2pManager.discoverPeers(wifiP2pChannel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                connectionStatus = "Discovering peers..."
                Log.d("MainActivity", "Discovery started")
            }

            override fun onFailure(reason: Int) {
                connectionStatus = "Discovery failed ($reason)"
                Log.e("MainActivity", "Discovery failed: $reason")
            }
        })
    }

    private fun connectToDevice(device: WifiP2pDevice) {
        val config = WifiP2pConfig().apply {
            deviceAddress = device.deviceAddress
            wps.setup = WpsInfo.PBC
        }

        wifiP2pManager.connect(wifiP2pChannel, config, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                connectionStatus = "Connecting to ${device.deviceName}..."
                Log.d("MainActivity", "Connecting to ${device.deviceName}")
            }

            override fun onFailure(reason: Int) {
                connectionStatus = "Failed to connect ($reason)"
                Log.e("MainActivity", "Failed to connect: $reason")
            }
        })
    }
}
