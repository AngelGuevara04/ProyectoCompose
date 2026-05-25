package com.example.proyectocompose.persistencia.model

import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

data class Mensaje(
    val id: String = "",
    val conversacionId: String = "",
    val senderId: String = "",
    val text: String = "",
    @ServerTimestamp
    val timestamp: Date? = null
) {
    constructor() : this("", "", "", "", null)
}