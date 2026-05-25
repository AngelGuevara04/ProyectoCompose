package com.example.proyectocompose.presentacion.bitacora

import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.proyectocompose.persistencia.model.EntradaBitacora
import com.example.proyectocompose.persistencia.model.EstadoReparacion
import com.example.proyectocompose.persistencia.model.Reparacion
import com.example.proyectocompose.persistencia.model.Reseña
import com.example.proyectocompose.procesamiento.ControladorSesion
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class BitacoraViewModel(private val controladorSesion: ControladorSesion, private val savedStateHandle: SavedStateHandle) : ViewModel() {

    private val reparacionId: String? = savedStateHandle.get<String>("reparacionId")
    val userId: String?
        get() = controladorSesion.getUsuarioActual()?.uid

    var reparacion by mutableStateOf<Reparacion?>(null)
    var nuevaEntradaEtapa by mutableStateOf("")
    var nuevaEntradaNotas by mutableStateOf("")
    var isLoading by mutableStateOf(false)
    var errorMessage by mutableStateOf<String?>(null)
    val evidenciaImagenes = mutableStateListOf<String>()
    val etapasDisponibles = listOf("En diagnóstico", "Esperando piezas", "En reparación", "Reparado", "Entregado")

    var calificacionReseña by mutableStateOf(0)
    var comentarioReseña by mutableStateOf("")
    
    var showDatePicker by mutableStateOf(false)
    var fechaEstimadaSeleccionada by mutableStateOf<Date?>(null)

    init {
        cargarDatos()
    }

    private fun cargarDatos() {
        if (!reparacionId.isNullOrBlank()) {
            viewModelScope.launch {
                isLoading = true
                reparacion = controladorSesion.getReparacion(reparacionId)
                fechaEstimadaSeleccionada = reparacion?.fechaEstimadaEntrega
                isLoading = false
            }
        }
    }

    fun onNuevaEntradaEtapaChanged(etapa: String) {
        nuevaEntradaEtapa = etapa
    }

    fun onNuevaEntradaNotasChanged(notas: String) {
        nuevaEntradaNotas = notas
    }

    fun onImageAdded(bitmap: Bitmap?) {
        bitmap?.let {
            val outputStream = ByteArrayOutputStream()
            it.compress(Bitmap.CompressFormat.JPEG, 50, outputStream)
            val imageBase64 = Base64.encodeToString(outputStream.toByteArray(), Base64.DEFAULT)
            evidenciaImagenes.add(imageBase64)
        }
    }

    fun onImageRemoved(index: Int) {
        evidenciaImagenes.removeAt(index)
    }
    
    fun onFechaEstimadaSelected(millis: Long?) {
        millis?.let {
            // El DatePicker devuelve milisegundos en UTC (comienzo del día).
            // Para evitar que el desfase horario local lo mueva al día anterior,
            // creamos un calendario en UTC, asignamos el tiempo y luego lo pasamos a Date.
            val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            calendar.timeInMillis = it
            // Añadimos 12 horas para estar en medio del día y que ningún desfase lo mueva de fecha
            calendar.add(Calendar.HOUR_OF_DAY, 12)
            fechaEstimadaSeleccionada = calendar.time
        }
        showDatePicker = false
    }

    fun onGuardarNuevaEntradaClicked() {
        if (nuevaEntradaEtapa.isBlank() || nuevaEntradaNotas.isBlank()) {
            errorMessage = "Completa todos los campos."
            return
        }
        
        viewModelScope.launch {
            isLoading = true
            val nuevaEntrada = EntradaBitacora(
                autorId = userId!!,
                etapa = nuevaEntradaEtapa,
                notas = nuevaEntradaNotas,
                imagenes = evidenciaImagenes.toList(),
                timestamp = Date()
            )

            val errorMsg = controladorSesion.anadirEntradaBitacora(reparacionId!!, nuevaEntrada)
            if (errorMsg == null) {
                val updates = mutableMapOf<String, Any>()
                if (nuevaEntradaEtapa == "Entregado") {
                    updates["estado"] = EstadoReparacion.ENTREGADO.name
                }
                if (fechaEstimadaSeleccionada != null) {
                    updates["fechaEstimadaEntrega"] = fechaEstimadaSeleccionada!!
                }
                
                if (updates.isNotEmpty()) {
                    controladorSesion.actualizarReparacion(reparacionId, updates)
                }
                
                cargarDatos()
                nuevaEntradaEtapa = ""
                nuevaEntradaNotas = ""
                evidenciaImagenes.clear()
            } else {
                errorMessage = errorMsg
            }
            isLoading = false
        }
    }

    fun enviarReseña() {
        if (calificacionReseña == 0 || comentarioReseña.isBlank()) {
            errorMessage = "Por favor, selecciona una calificación y escribe un comentario."
            return
        }

        viewModelScope.launch {
            isLoading = true
            val userProfile = controladorSesion.getUsuario(userId!!)
            val reseña = Reseña(
                clienteId = userId!!,
                clienteNombre = userProfile?.nombre ?: "Cliente",
                comentario = comentarioReseña,
                calificacion = calificacionReseña,
                fecha = Date()
            )

            val success = controladorSesion.guardarReseñaEnReparacion(reparacionId!!, reseña)
            if (success) {
                controladorSesion.actualizarEstadoReparacion(reparacionId, EstadoReparacion.CERRADO.name)
                cargarDatos()
            } else {
                errorMessage = "Error al guardar la reseña."
            }
            isLoading = false
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val savedStateHandle = extras.createSavedStateHandle()
                return BitacoraViewModel(ControladorSesion(), savedStateHandle) as T
            }
        }
    }
}