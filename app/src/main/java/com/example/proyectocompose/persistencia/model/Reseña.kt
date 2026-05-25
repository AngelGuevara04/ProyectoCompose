package com.example.proyectocompose.persistencia.model

import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

data class Reseña(
    val clienteId: String = "",
    val clienteNombre: String = "",
    val comentario: String = "",
    val calificacion: Int = 0, // 1-5 estrellas
    @ServerTimestamp
    val fecha: Date? = null
) {
    constructor() : this("", "", "", 0, null)
}