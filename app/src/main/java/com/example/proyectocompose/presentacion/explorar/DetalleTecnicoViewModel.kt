package com.example.proyectocompose.presentacion.explorar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.proyectocompose.persistencia.model.Reparacion
import com.example.proyectocompose.persistencia.model.Usuario
import com.example.proyectocompose.procesamiento.ControladorSesion
import kotlinx.coroutines.launch

class DetalleTecnicoViewModel(
    private val controladorSesion: ControladorSesion,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val tecnicoId: String? = savedStateHandle.get<String>("tecnicoId")
    
    var tecnico by mutableStateOf<Usuario?>(null)
    var reparacionesCompletadas by mutableStateOf<List<Reparacion>>(emptyList())
    var isLoading by mutableStateOf(true)

    init {
        cargarDatos()
    }

    private fun cargarDatos() {
        tecnicoId?.let { id ->
            viewModelScope.launch {
                isLoading = true
                tecnico = controladorSesion.getUsuario(id)
                // Obtener todas las reparaciones donde este técnico fue asignado y están cerradas/entregadas
                val todas = controladorSesion.getPublicacionesReparacion()
                reparacionesCompletadas = todas.filter { 
                    it.tecnicoAsignadoId == id && it.reseña != null 
                }
                isLoading = false
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val savedStateHandle = extras.createSavedStateHandle()
                return DetalleTecnicoViewModel(ControladorSesion(), savedStateHandle) as T
            }
        }
    }
}