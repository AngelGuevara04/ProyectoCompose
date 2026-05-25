package com.example.proyectocompose.presentacion.perfil

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectocompose.persistencia.model.Usuario
import com.example.proyectocompose.procesamiento.ControladorSesion
import com.example.proyectocompose.procesamiento.DeleteAccountResult
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PerfilViewModel(private val controladorSesion: ControladorSesion) : ViewModel() {

    var usuario by mutableStateOf<Usuario?>(null)
    var isLoading by mutableStateOf(true)
    var errorMessage by mutableStateOf<String?>(null)
    var logoutSuccess by mutableStateOf(false)
    var isEditing by mutableStateOf(false)
    var showDeleteAccountDialog by mutableStateOf(false)
    var showReauthenticationDialog by mutableStateOf(false)
    var reauthenticationError by mutableStateOf<String?>(null)
    var showDatePicker by mutableStateOf(false)

    val aniosExperienciaDisponibles = listOf("Menos de 1 año", "1-3 años", "3-5 años", "5-10 años", "Más de 10 años")

    init {
        cargarDatosUsuario()
    }

    private fun cargarDatosUsuario() {
        viewModelScope.launch {
            isLoading = true
            val firebaseUser = controladorSesion.getUsuarioActual()
            if (firebaseUser != null) {
                var perfilUsuario = controladorSesion.getUsuario(firebaseUser.uid)
                if (perfilUsuario == null) {
                    perfilUsuario = Usuario(
                        uid = firebaseUser.uid,
                        email = firebaseUser.email ?: "",
                        nombre = firebaseUser.displayName ?: "Usuario"
                    )
                    controladorSesion.crearDocumentoUsuario(perfilUsuario)
                }
                usuario = perfilUsuario
            } else {
                errorMessage = "No se pudo obtener la sesión del usuario."
            }
            isLoading = false
        }
    }

    fun onEditToggle() {
        if (isEditing) {
            // Si se cancela la edición, recargar los datos originales
            cargarDatosUsuario()
        }
        isEditing = !isEditing
    }

    fun onNombreChanged(nombre: String) {
        usuario = usuario?.copy(nombre = nombre)
    }

    fun onTelefonoChanged(telefono: String) {
        usuario = usuario?.copy(telefono = telefono)
    }

    fun onAniosExperienciaChanged(anios: String) {
        usuario = usuario?.copy(añosExperiencia = anios)
    }

    fun onShowDatePicker(show: Boolean) {
        showDatePicker = show
    }

    fun onFechaNacimientoSelected(millis: Long?) {
        millis?.let {
            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            usuario = usuario?.copy(fechaNacimiento = sdf.format(Date(it)))
        }
        showDatePicker = false
    }

    fun onEspecialidadAdded(especialidad: String) {
        if (especialidad.isNotBlank() && usuario?.especialidades?.contains(especialidad) == false) {
            val updatedEspecialidades = usuario?.especialidades.orEmpty() + especialidad
            usuario = usuario?.copy(especialidades = updatedEspecialidades)
        }
    }

    fun onEspecialidadRemoved(especialidad: String) {
        val updatedEspecialidades = usuario?.especialidades.orEmpty() - especialidad
        usuario = usuario?.copy(especialidades = updatedEspecialidades)
    }

    fun onGuardarClicked() {
        usuario?.let { user ->
            viewModelScope.launch {
                isLoading = true
                val updates = mutableMapOf<String, Any>(
                    "nombre" to user.nombre,
                    "telefono" to user.telefono,
                    "especialidades" to user.especialidades,
                    "fechaNacimiento" to user.fechaNacimiento
                )
                if (user.esTecnico) {
                    updates["añosExperiencia"] = user.añosExperiencia
                }

                val success = controladorSesion.actualizarUsuario(user.uid, updates)
                if (success) {
                    isEditing = false
                    errorMessage = null
                } else {
                    errorMessage = "No se pudieron guardar los cambios."
                }
                isLoading = false
            }
        } ?: run {
            errorMessage = "No hay datos de usuario para guardar."
        }
    }

    fun subirFotoPerfil(uri: Uri) {
        viewModelScope.launch {
            isLoading = true
            val user = usuario
            if (user != null) {
                val nuevaFotoUrl = controladorSesion.subirFotoPerfil(user.uid, uri)
                if (nuevaFotoUrl != null) {
                    controladorSesion.actualizarUsuario(user.uid, mapOf("fotoUrl" to nuevaFotoUrl))
                    usuario = usuario?.copy(fotoUrl = nuevaFotoUrl) // Actualiza el estado local
                } else {
                    errorMessage = "Error al subir la imagen."
                }
            } else {
                errorMessage = "No hay usuario para asociar la foto."
            }
            isLoading = false
        }
    }

    fun onCerrarSesionClicked() {
        controladorSesion.cerrarSesion()
        logoutSuccess = true
    }

    fun onDeleteAccountClicked() {
        showDeleteAccountDialog = true
    }

    fun onDismissDeleteAccountDialog() {
        showDeleteAccountDialog = false
    }

    fun onConfirmDeleteAccount() {
        showDeleteAccountDialog = false
        viewModelScope.launch {
            when (controladorSesion.eliminarCuenta()) {
                is DeleteAccountResult.Success -> logoutSuccess = true
                is DeleteAccountResult.RequiresRecentLogin -> showReauthenticationDialog = true
                is DeleteAccountResult.Failure -> errorMessage = "Error al eliminar la cuenta."
            }
        }
    }

    fun onReauthenticateAndDelete(password: String) {
        viewModelScope.launch {
            isLoading = true
            reauthenticationError = null
            val reauthSuccess = controladorSesion.reautenticarUsuario(password)
            if (reauthSuccess) {
                when (controladorSesion.eliminarCuenta()) {
                    is DeleteAccountResult.Success -> {
                        showReauthenticationDialog = false
                        logoutSuccess = true
                    }
                    else -> reauthenticationError = "No se pudo eliminar la cuenta después de reautenticar."
                }
            } else {
                reauthenticationError = "La contraseña es incorrecta."
            }
            isLoading = false
        }
    }

    fun onDismissReauthenticationDialog() {
        showReauthenticationDialog = false
        reauthenticationError = null
    }
}