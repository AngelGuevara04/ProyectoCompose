package com.example.proyectocompose.presentacion.reparaciones

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectocompose.persistencia.model.Reparacion
import com.example.proyectocompose.persistencia.model.Usuario
import com.example.proyectocompose.procesamiento.ControladorSesion
import kotlinx.coroutines.launch

class ReparacionesViewModel(private val controladorSesion: ControladorSesion) : ViewModel() {

    var reparaciones by mutableStateOf<List<Reparacion>>(emptyList())
    var isLoading by mutableStateOf(true)
    var usuario by mutableStateOf<Usuario?>(null)
    
    val esTecnico: Boolean
        get() = usuario?.esTecnico == true
        
    val perfilCompleto: Boolean
        get() {
            val u = usuario ?: return false
            val basicoCompleto = u.nombre.isNotBlank() && 
                                 u.telefono.isNotBlank() && 
                                 u.fechaNacimiento.isNotBlank()
            
            return if (u.esTecnico) {
                basicoCompleto && u.especialidades.isNotEmpty() && u.añosExperiencia.isNotBlank()
            } else {
                basicoCompleto
            }
        }

    private val userId: String?
        get() = controladorSesion.getUsuarioActual()?.uid

    var solicitudesDeTecnicos by mutableStateOf<List<Usuario>>(emptyList())
    var reparacionParaAsignar by mutableStateOf<Reparacion?>(null)


    init {
        cargarDatosIniciales()
    }

    private fun cargarDatosIniciales() {
        viewModelScope.launch {
            isLoading = true
            val currentUser = controladorSesion.getUsuarioActual()
            if (currentUser != null) {
                usuario = controladorSesion.getUsuario(currentUser.uid)
            }
            reparaciones = controladorSesion.getPublicacionesReparacion()
            isLoading = false
        }
    }

    fun onSolicitarReparacionClicked(reparacionId: String) {
        if (userId == null) return

        viewModelScope.launch {
            val success = controladorSesion.solicitarReparacion(reparacionId, userId!!)
            if (success) {
                refrescar()
            }
        }
    }

    fun onVerSolicitudesClicked(reparacion: Reparacion) {
        viewModelScope.launch {
            solicitudesDeTecnicos = controladorSesion.getUsuarios(reparacion.solicitudesTecnicos)
            reparacionParaAsignar = reparacion
        }
    }

    fun onTecnicoAsignado(reparacionId: String, tecnicoId: String) {
        viewModelScope.launch {
            val success = controladorSesion.asignarTecnicoAReparacion(reparacionId, tecnicoId)
            if (success) {
                refrescar()
            }
            onDismissDialog()
        }
    }

    fun onDismissDialog() {
        reparacionParaAsignar = null
        solicitudesDeTecnicos = emptyList()
    }

    fun refrescar() {
        cargarDatosIniciales()
    }
}