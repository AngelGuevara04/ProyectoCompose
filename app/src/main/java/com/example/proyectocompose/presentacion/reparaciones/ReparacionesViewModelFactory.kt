package com.example.proyectocompose.presentacion.reparaciones

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.proyectocompose.procesamiento.ControladorSesion

class ReparacionesViewModelFactory : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ReparacionesViewModel::class.java)) {
            return ReparacionesViewModel(controladorSesion = ControladorSesion()) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}