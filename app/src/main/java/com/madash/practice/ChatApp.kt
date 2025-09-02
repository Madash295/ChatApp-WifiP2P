package com.madash.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material.icons.filled.Send
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.madash.practice.ui.theme.PracticeTheme




data class Message(
    val text: String,
    val userName: String){

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun chatscreen() {
    Scaffold(
        bottomBar = { BottomBar() },
        topBar = {

        TopAppBar(
            { Text("Chat Screen") },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Blue,
                titleContentColor = Color.White
            )
        )

        }
    ) { innerPadding ->
      Column(modifier = Modifier.padding(innerPadding)) {

          maincontent()




      }
    }
}
@Composable
fun maincontent(){

    // Dummy list of messages
    val messageList = listOf(
        Message("Hello", "User1"),
        Message("Hi there!", "User2"),
        Message("How are you?", "User1"),
        Message("I'm good, thanks!", "User2")
    )
    LazyColumn (modifier = Modifier.fillMaxSize().padding(8.dp)){
        items(messageList.size) { index ->
            MessageBubble(message = messageList[index])
        }
    }

}

@Composable
fun BottomBar() {

    Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TextField(
            value = "",
            onValueChange = {},
            label = { Text("Enter your message") },
            modifier = Modifier.background(color = Color.LightGray, shape = RoundedCornerShape(20.dp)),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            )
        )

            Button(onClick = { /*TODO*/ },
                modifier = Modifier.padding(start = 8.dp)

            ) {

                Icon(Icons.Filled.Send, contentDescription = "Send Message")
        }
    }


}

@Composable
fun MessageBubble(message: Message) {


    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = if (message.userName == "User1") Arrangement.End else Arrangement.Start
    ) {
        Text(
            text = "${message.userName}: ${message.text}",
            modifier = Modifier
                .background(if (message.userName == "User1") Color.Blue else Color.Gray, RoundedCornerShape(8.dp))
                .padding(8.dp),
            color = Color.White
        )
    }
}






@Preview
@Composable
fun chatscreenPreview() {

    PracticeTheme {
    chatscreen()
}
}