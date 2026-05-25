package com.example.proyectocompose.persistencia.model

import com.google.firebase.firestore.IgnoreExtraProperties

@IgnoreExtraProperties
data class Usuario(
    val uid: String = "",
    val nombre: String = "",
    val email: String = "",
    val telefono: String = "",
    val fechaNacimiento: String = "",
    val fotoUrl: String = "",
    val esTecnico: Boolean = false,
    val especialidades: List<String> = emptyList(),
    val añosExperiencia: String = ""
) {
    constructor() : this("", "", "", "", "", "", false, emptyList(), "")
}
