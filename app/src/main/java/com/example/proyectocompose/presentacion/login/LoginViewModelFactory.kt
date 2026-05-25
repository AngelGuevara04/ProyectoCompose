package com.example.proyectocompose.presentacion.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.proyectocompose.procesamiento.ControladorSesion

class LoginViewModelFactory : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LoginViewModel::class.java)) {
            return LoginViewModel(controladorSesion = ControladorSesion()) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
