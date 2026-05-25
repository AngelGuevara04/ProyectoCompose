package com.example.proyectocompose.presentacion.registro

import android.util.Patterns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectocompose.persistencia.model.Usuario
import com.example.proyectocompose.procesamiento.ControladorSesion
import com.example.proyectocompose.procesamiento.RegistrationResult
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class RegistroViewModel(private val controladorSesion: ControladorSesion) : ViewModel() {

    var isLoading by mutableStateOf(false)
    var registrationSuccess by mutableStateOf(false)
    var username by mutableStateOf("")
    var email by mutableStateOf("")
    var phoneNumber by mutableStateOf("")
    var password by mutableStateOf("")
    var confirmPassword by mutableStateOf("")
    var errorMessage by mutableStateOf<String?>(null)
    var esTecnico by mutableStateOf(false)
    
    // Cambio a lista para soportar múltiples especialidades
    val especialidadesSeleccionadas = mutableStateListOf<String>()
    val especialidadesDisponibles = listOf("Móviles", "Computadoras", "Línea Blanca", "Televisores", "Otro")
    var especialidadMenuExpanded by mutableStateOf(false)
    var otraEspecialidad by mutableStateOf("")
    
    val aniosExperienciaDisponibles = listOf("Menos de 1 año", "1-2 años", "3-5 años", "6-10 años", "Más de 10 años")
    var aniosExperiencia by mutableStateOf("")
    var aniosExperienciaMenuExpanded by mutableStateOf(false)
    
    var fechaNacimiento by mutableStateOf<String?>(null)
    private var fechaNacimientoMillis by mutableStateOf<Long?>(null)
    var mostrarDatePicker by mutableStateOf(false)

    fun onUsernameChanged(newUsername: String) { username = newUsername }
    fun onEmailChanged(newEmail: String) { email = newEmail }
    fun onPhoneNumberChanged(newPhoneNumber: String) { phoneNumber = newPhoneNumber }
    fun onPasswordChanged(newPassword: String) { password = newPassword }
    fun onConfirmPasswordChanged(newConfirmPassword: String) { confirmPassword = newConfirmPassword }

    fun onEsTecnicoChanged(isTecnico: Boolean) {
        esTecnico = isTecnico
        if (!isTecnico) {
            especialidadesSeleccionadas.clear()
            otraEspecialidad = ""
            aniosExperiencia = ""
        }
    }

    fun onEspecialidadToggle(esp: String) {
        if (especialidadesSeleccionadas.contains(esp)) {
            especialidadesSeleccionadas.remove(esp)
        } else {
            especialidadesSeleccionadas.add(esp)
        }
        especialidadMenuExpanded = false
    }

    fun onOtraEspecialidadChanged(newOtraEspecialidad: String) { otraEspecialidad = newOtraEspecialidad }
    fun onEspecialidadMenuDismiss() { especialidadMenuExpanded = false }
    fun onEspecialidadMenuExpanded() { especialidadMenuExpanded = true }

    fun onAniosExperienciaChanged(newAnios: String) {
        aniosExperiencia = newAnios
        aniosExperienciaMenuExpanded = false
    }

    fun onAniosExperienciaMenuDismiss() { aniosExperienciaMenuExpanded = false }
    fun onAniosExperienciaMenuExpanded() { aniosExperienciaMenuExpanded = true }

    fun onShowDatePicker(show: Boolean) { mostrarDatePicker = show }

    fun onFechaNacimientoSelected(millis: Long?) {
        fechaNacimientoMillis = millis
        millis?.let {
            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            fechaNacimiento = sdf.format(Date(it))
        }
        mostrarDatePicker = false
    }

    fun onRegisterClicked() {
        if (!validateFields()) return

        viewModelScope.launch {
            isLoading = true
            val listaFinal = especialidadesSeleccionadas.toMutableList()
            if (listaFinal.contains("Otro") && otraEspecialidad.isNotBlank()) {
                listaFinal.remove("Otro")
                listaFinal.add(otraEspecialidad)
            }
            
            val usuario = Usuario(
                nombre = username,
                email = email,
                telefono = phoneNumber,
                fechaNacimiento = fechaNacimiento ?: "",
                esTecnico = esTecnico,
                especialidades = listaFinal,
                añosExperiencia = if (esTecnico) aniosExperiencia else ""
            )

            when (val result = controladorSesion.registrarUsuario(usuario, password)) {
                is RegistrationResult.Success -> registrationSuccess = true
                is RegistrationResult.EmailAlreadyInUse -> errorMessage = "El correo electrónico ya está en uso."
                is RegistrationResult.Failure -> errorMessage = result.error
            }
            isLoading = false
        }
    }

    private fun validateFields(): Boolean {
        errorMessage = null
        if (password.length < 8 || password.length > 12) {
            errorMessage = "La contraseña debe tener entre 8 y 12 caracteres."
            return false
        }
        if (password != confirmPassword) {
            errorMessage = "Las contraseñas no coinciden."
            return false
        }
        if (username.isBlank() || email.isBlank() || password.isBlank() || fechaNacimiento == null) {
            errorMessage = "Por favor, completa todos los campos obligatorios."
            return false
        }
        if (!Patterns.PHONE.matcher(phoneNumber).matches()) {
            errorMessage = "El formato del número de teléfono no es válido."
            return false
        }
        fechaNacimientoMillis?.let {
            val dob = Calendar.getInstance()
            dob.timeInMillis = it
            val today = Calendar.getInstance()
            var age = today.get(Calendar.YEAR) - dob.get(Calendar.YEAR)
            if (today.get(Calendar.DAY_OF_YEAR) < dob.get(Calendar.DAY_OF_YEAR)) {
                age--
            }
            if (age < 18) {
                errorMessage = "Debes ser mayor de 18 años para registrarte."
                return false
            }
        }
        if (esTecnico) {
            if (especialidadesSeleccionadas.isEmpty() || aniosExperiencia.isBlank()) {
                errorMessage = "Como técnico, debes indicar al menos una especialidad."
                return false
            }
            if (especialidadesSeleccionadas.contains("Otro") && otraEspecialidad.isBlank()) {
                errorMessage = "Debes especificar tu especialidad en el campo 'Otro'."
                return false
            }
        }
        return true
    }
}