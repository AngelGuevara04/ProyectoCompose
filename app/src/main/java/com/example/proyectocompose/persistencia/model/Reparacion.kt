package com.example.proyectocompose.persistencia.model

import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

enum class EstadoReparacion {
    ABIERTO,
    EN_PROGRESO,
    ENTREGADO,
    CERRADO
}

@IgnoreExtraProperties
data class Reparacion(
    val id: String = "",
    val userId: String = "",
    val titulo: String = "",
    val descripcion: String = "",
    val categoria: String = "",
    val queEs: String = "",
    val imagenes: List<String> = emptyList(),
    val estado: String = EstadoReparacion.ABIERTO.name,
    val solicitudesTecnicos: List<String> = emptyList(),
    val tecnicoAsignadoId: String? = null,
    val bitacora: List<EntradaBitacora> = emptyList(),
    val reseña: Reseña? = null,
    val fechaEstimadaEntrega: Date? = null,
    @ServerTimestamp
    val fechaCreacion: Date? = null,
    val fechaInicioReparacion: Date? = null
) {
    constructor() : this("", "", "", "", "", "", emptyList(), EstadoReparacion.ABIERTO.name, emptyList(), null, emptyList(), null, null, null, null)
}