package com.example.proyectocompose.persistencia.model

import java.util.Date

data class EntradaBitacora(
    val id: String = "",
    val autorId: String = "",
    val etapa: String = "",
    val notas: String = "",
    val imagenes: List<String> = emptyList(),
    val timestamp: Date? = null
) {
    constructor() : this("", "", "", "", emptyList(), null)
}