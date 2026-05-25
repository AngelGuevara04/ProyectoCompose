package com.example.proyectocompose.presentacion.login

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectocompose.procesamiento.ControladorSesion
import com.example.proyectocompose.procesamiento.LoginResult
import kotlinx.coroutines.launch

class LoginViewModel(private val controladorSesion: ControladorSesion) : ViewModel() {

    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var errorMessage by mutableStateOf<String?>(null)
    var isLoading by mutableStateOf(false)
    var loginSuccess by mutableStateOf(false)
    var showEmailNotVerifiedDialog by mutableStateOf(false)
    var resendEmailLoading by mutableStateOf(false)
    var resendEmailMessage by mutableStateOf<String?>(null)

    var showForgotPasswordDialog by mutableStateOf(false)
    var forgotPasswordLoading by mutableStateOf(false)
    var forgotPasswordMessage by mutableStateOf<String?>(null)


    fun onEmailChanged(newEmail: String) {
        email = newEmail
    }

    fun onPasswordChanged(newPassword: String) {
        password = newPassword
    }

    fun onLoginClicked() {
        if (email.isBlank() || password.isBlank()) {
            errorMessage = "Por favor, ingresa tu correo y contraseña."
            return
        }

        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            showEmailNotVerifiedDialog = false
            resendEmailMessage = null

            when (val result = controladorSesion.autenticarUsuario(email, password)) {
                is LoginResult.Success -> {
                    loginSuccess = true
                }
                is LoginResult.EmailNotVerified -> {
                    errorMessage = "Tu correo electrónico no ha sido verificado."
                    showEmailNotVerifiedDialog = true
                }
                is LoginResult.Failure -> {
                    errorMessage = result.error
                }
            }
            isLoading = false
        }
    }

    fun onResendVerificationEmailClicked() {
        viewModelScope.launch {
            resendEmailLoading = true
            resendEmailMessage = null
            val success = controladorSesion.reenviarCorreoVerificacion()
            if (success) {
                resendEmailMessage = "Correo de verificación reenviado."
            } else {
                resendEmailMessage = "Error al reenviar el correo."
            }
            resendEmailLoading = false
        }
    }
    
    fun onDismissEmailNotVerifiedDialog() {
        showEmailNotVerifiedDialog = false
    }

    fun onShowForgotPasswordDialog() {
        showForgotPasswordDialog = true
        forgotPasswordMessage = null
    }

    fun onDismissForgotPasswordDialog() {
        showForgotPasswordDialog = false
    }

    fun onForgotPasswordClicked(email: String) {
        viewModelScope.launch {
            forgotPasswordLoading = true
            forgotPasswordMessage = null
            val success = controladorSesion.enviarCorreoRecuperacion(email)
            if (success) {
                forgotPasswordMessage = "Se ha enviado un correo de recuperación a tu dirección."
            } else {
                forgotPasswordMessage = "Error al enviar el correo de recuperación."
            }
            forgotPasswordLoading = false
        }
    }
}