package com.example.proyectocompose.presentacion.explorar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectocompose.persistencia.model.Usuario
import com.example.proyectocompose.procesamiento.ControladorSesion
import kotlinx.coroutines.launch

class ExplorarViewModel(private val controladorSesion: ControladorSesion) : ViewModel() {

    private var todosLosTecnicos by mutableStateOf<List<Usuario>>(emptyList())
    var tecnicosFiltrados by mutableStateOf<List<Usuario>>(emptyList())
    var isLoading by mutableStateOf(true)
    var searchQuery by mutableStateOf("")

    init {
        cargarTecnicos()
    }

    private fun cargarTecnicos() {
        viewModelScope.launch {
            isLoading = true
            todosLosTecnicos = controladorSesion.getTecnicos()
            tecnicosFiltrados = todosLosTecnicos
            isLoading = false
        }
    }

    // Función para filtrar los técnicos por nombre o especialidad
    fun onSearchQueryChanged(query: String) {
        searchQuery = query
        tecnicosFiltrados = if (query.isBlank()) {
            todosLosTecnicos
        } else {
            todosLosTecnicos.filter { tecnico ->
                tecnico.nombre.contains(query, ignoreCase = true) ||
                tecnico.especialidades.any { it.contains(query, ignoreCase = true) }
            }
        }
    }
}