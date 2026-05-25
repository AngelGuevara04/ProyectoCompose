package com.example.proyectocompose.presentacion.reparaciones

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.proyectocompose.procesamiento.ControladorSesion

class CrearReparacionViewModelFactory : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CrearReparacionViewModel::class.java)) {
            return CrearReparacionViewModel(controladorSesion = ControladorSesion()) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}