package com.example.proyectocompose.presentacion.reparaciones

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun ChatScreen(viewModel: ChatViewModel = viewModel(factory = ChatViewModel.Factory)) {
    val mensajes by viewModel.mensajes.collectAsState()

    Scaffold(
        bottomBar = {
            ChatInput(onSendMessage = { viewModel.onEnviarMensajeClicked() },
                message = viewModel.mensajeActual,
                onMessageChange = { viewModel.onMensajeChanged(it) })
        }
    ) {
        LazyColumn(modifier = Modifier.padding(it).padding(16.dp), reverseLayout = true) {
            items(mensajes.reversed()) { mensaje ->
                val isMyMessage = mensaje.senderId == viewModel.userId
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = if (isMyMessage) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Text(
                        text = mensaje.text,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isMyMessage) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer)
                            .padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ChatInput(
    onSendMessage: () -> Unit,
    message: String,
    onMessageChange: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = message,
            onValueChange = onMessageChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text("Escribe un mensaje...") }
        )
        Spacer(modifier = Modifier.width(8.dp))
        IconButton(onClick = onSendMessage, enabled = message.isNotBlank()) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar")
        }
    }
}