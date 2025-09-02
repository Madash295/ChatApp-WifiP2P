package com.madash.practice

import android.net.wifi.p2p.WifiP2pDevice
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp


@Composable
fun ChooseConnection(
    peers: List<WifiP2pDevice>,
    connectionStatus: String,
    onCreateClicked: () -> Unit,
    onJoinClicked: () -> Unit,
    onPeerSelected: (WifiP2pDevice) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        // Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = { onCreateClicked() }) {
                Text(text = "Create Connection")
            }
            Button(onClick = { onJoinClicked() }) {
                Text(text = "Join Connection")
            }
        }

        // 🔹 Show current connection status
        Text("Connection Status: $connectionStatus")

        // 🔹 List of discovered peers
        LazyColumn {
            items(peers.size) { index ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                        .clickable { onPeerSelected(peers[index]) }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Name: ${peers[index].deviceName}")
                        Text("Address: ${peers[index].deviceAddress}")
                        Text("Status: ${peers[index].status}")
                    }
                }
            }
        }
    }
}





@Composable
@Preview(showBackground = true)
fun PracticePreview() {
    ChooseConnection(
        onCreateClicked = {},
        onJoinClicked = {},
        peers = emptyList(),
        connectionStatus = "Disconnected",
        onPeerSelected = {}
    )
}