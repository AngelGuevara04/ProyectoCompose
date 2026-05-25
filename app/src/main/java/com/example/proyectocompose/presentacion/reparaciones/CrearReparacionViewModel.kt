package com.example.proyectocompose.presentacion.reparaciones

import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.example.proyectocompose.persistencia.model.Reparacion
import com.example.proyectocompose.procesamiento.ControladorSesion
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

class CrearReparacionViewModel(private val controladorSesion: ControladorSesion) : ViewModel() {

    var titulo by mutableStateOf("")
    var descripcion by mutableStateOf("")
    var categoria by mutableStateOf("")
    var queEs by mutableStateOf("")
    var isLoading by mutableStateOf(false)
    var errorMessage by mutableStateOf<String?>(null)
    var postSuccess by mutableStateOf(false)
    val imagenes = mutableStateListOf<String>()

    fun onTituloChanged(newTitulo: String) {
        if (newTitulo.length <= 100 && !newTitulo.contains("\n")) {
            titulo = newTitulo
        }
    }

    fun onDescripcionChanged(newDescripcion: String) {
        if (newDescripcion.length <= 1000) {
            descripcion = newDescripcion
        }
    }

    fun onCategoriaChanged(newCategoria: String) {
        if (newCategoria.length <= 50 && !newCategoria.contains("\n")) {
            categoria = newCategoria
        }
    }

    fun onQueEsChanged(newQueEs: String) {
        if (newQueEs.length <= 50 && !newQueEs.contains("\n")) {
            queEs = newQueEs
        }
    }

    fun onImageAdded(bitmap: Bitmap?) {
        bitmap?.let {
            val outputStream = ByteArrayOutputStream()
            it.compress(Bitmap.CompressFormat.JPEG, 50, outputStream)
            val imageBase64 = Base64.encodeToString(outputStream.toByteArray(), Base64.DEFAULT)
            imagenes.add(imageBase64)
        }
    }

    fun onImageRemoved(index: Int) {
        imagenes.removeAt(index)
    }

    fun onPublicarClicked() {
        if (titulo.isBlank() || descripcion.isBlank() || categoria.isBlank() || queEs.isBlank()) {
            errorMessage = "Por favor, completa todos los campos."
            return
        }

        viewModelScope.launch {
            isLoading = true
            val userId = controladorSesion.getUsuarioActual()?.uid
            if (userId == null) {
                errorMessage = "Error: No se ha podido identificar al usuario."
                isLoading = false
                return@launch
            }

            val reparacion = Reparacion(
                userId = userId,
                titulo = titulo,
                descripcion = descripcion,
                categoria = categoria,
                queEs = queEs,
                imagenes = imagenes
            )

            val success = controladorSesion.crearPublicacionReparacion(reparacion)

            if (success) {
                postSuccess = true
            } else {
                errorMessage = "Ha ocurrido un error al crear la publicación."
            }
            isLoading = false
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CrearReparacionViewModel(ControladorSesion())
            }
        }
    }
}