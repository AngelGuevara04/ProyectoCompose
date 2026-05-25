package com.example.proyectocompose.presentacion.explorar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.proyectocompose.procesamiento.ControladorSesion

class ExplorarViewModelFactory : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ExplorarViewModel::class.java)) {
            return ExplorarViewModel(controladorSesion = ControladorSesion()) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}