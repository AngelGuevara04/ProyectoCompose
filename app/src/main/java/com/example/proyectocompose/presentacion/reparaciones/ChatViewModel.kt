package com.example.proyectocompose.presentacion.reparaciones

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.proyectocompose.persistencia.model.Mensaje
import com.example.proyectocompose.procesamiento.ControladorSesion
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatViewModel(private val controladorSesion: ControladorSesion, private val savedStateHandle: SavedStateHandle) : ViewModel() {

    private val conversacionId: String = savedStateHandle.get<String>("reparacionId") ?: ""
    val userId: String?
        get() = controladorSesion.getUsuarioActual()?.uid

    var mensajeActual by mutableStateOf("")

    val mensajes = controladorSesion.getMensajes(conversacionId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onMensajeChanged(nuevoMensaje: String) {
        mensajeActual = nuevoMensaje
    }

    fun onEnviarMensajeClicked() {
        if (mensajeActual.isBlank() || userId == null) return

        val mensaje = Mensaje(
            senderId = userId!!,
            text = mensajeActual
        )

        viewModelScope.launch {
            controladorSesion.enviarMensaje(conversacionId, mensaje)
            mensajeActual = ""
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val savedStateHandle = extras.createSavedStateHandle()
                return ChatViewModel(ControladorSesion(), savedStateHandle) as T
            }
        }
    }
}