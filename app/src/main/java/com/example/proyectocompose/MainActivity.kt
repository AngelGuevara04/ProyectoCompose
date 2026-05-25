package com.example.proyectocompose

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.proyectocompose.presentacion.MenuInicial
import com.example.proyectocompose.presentacion.login.VentanaInicioDeSesion
import com.example.proyectocompose.presentacion.registro.VentanaRegistro
import com.example.proyectocompose.procesamiento.ControladorSesion
import com.example.proyectocompose.ui.theme.ProyectoComposeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ProyectoComposeTheme {
                AppNavigation()
            }
        }
    }
}

// Gestiona la navegación principal de la app.
@Composable
fun AppNavigation() {
    val navController = rememberNavController()

    // --- Lógica de Sesión ---
    // Comprueba si hay un usuario con sesión activa en Firebase.
    val haySesionActiva = ControladorSesion().getUsuarioActual() != null

    // Decide la primera pantalla a mostrar.
    val pantallaDeInicio = if (haySesionActiva) "menu_inicial" else "inicio"

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = pantallaDeInicio, // Usa la variable para decidir dónde empezar.
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("inicio") { VentanaInicioDeSesion(navController = navController) }
            composable("registro") { VentanaRegistro(navController = navController) }
            composable("menu_inicial") { MenuInicial(navController = navController) }
        }
    }
}
