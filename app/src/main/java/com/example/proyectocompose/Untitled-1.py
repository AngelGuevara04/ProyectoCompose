import os
from docx import Document
from docx.shared import Pt
from docx.shared import Inches

# Lista completa y corregida con la información de cada archivo de código del proyecto.
code_files = [
    {
        "name": "MainActivity.kt",
        "description": "Es el punto de entrada principal de la aplicación. Configura la navegación inicial, decidiendo si mostrar la pantalla de inicio de sesión o el menú principal basado en si el usuario ya ha iniciado sesión.",
        "content": """package com.example.proyectocompose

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
"""
    },
    {
        "name": "ControladorSesion.kt",
        "description": "Clase central que gestiona toda la comunicación con Firebase. Actúa como un repositorio para manejar la autenticación de usuarios (inicio de sesión, registro), operaciones de base de datos con Firestore (obtener/actualizar datos) y la subida de archivos a Firebase Storage.",
        "content": """package com.example.proyectocompose.procesamiento

import android.net.Uri
import com.example.proyectocompose.persistencia.model.EntradaBitacora
import com.example.proyectocompose.persistencia.model.Mensaje
import com.example.proyectocompose.persistencia.model.Reparacion
import com.example.proyectocompose.persistencia.model.Reseña
import com.example.proyectocompose.persistencia.model.Usuario
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

// Resultados posibles para el inicio de sesión
sealed class LoginResult {
    data class Success(val user: FirebaseUser) : LoginResult()
    object EmailNotVerified : LoginResult()
    data class Failure(val error: String) : LoginResult()
}

// Resultados posibles para el registro de usuarios
sealed class RegistrationResult {
    data class Success(val user: FirebaseUser) : RegistrationResult()
    object EmailAlreadyInUse : RegistrationResult()
    data class Failure(val error: String) : RegistrationResult()
}

// Resultados posibles para eliminar cuenta
sealed class DeleteAccountResult {
    object Success : DeleteAccountResult()
    object RequiresRecentLogin : DeleteAccountResult()
    data class Failure(val error: String) : DeleteAccountResult()
}

class ControladorSesion {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
    
    // Referencias a las colecciones de la base de datos
    private val coleccionUsuarios = firestore.collection("usuarios")
    private val coleccionReparaciones = firestore.collection("reparaciones")
    private val coleccionConversaciones = firestore.collection("conversaciones")

    // Función para validar credenciales e iniciar sesión
    suspend fun autenticarUsuario(email: String, contrasena: String): LoginResult {
        return try {
            val authResult = auth.signInWithEmailAndPassword(email, contrasena).await()
            val user = authResult.user
            if (user != null) {
                user.reload().await()
                if (user.isEmailVerified) {
                    LoginResult.Success(user)
                } else {
                    LoginResult.EmailNotVerified
                }
            } else {
                LoginResult.Failure("No se pudo obtener el usuario.")
            }
        } catch (e: FirebaseAuthInvalidUserException) {
            LoginResult.Failure("El correo electrónico no está registrado.")
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            LoginResult.Failure("La contraseña es incorrecta.")
        } catch (e: Exception) {
            LoginResult.Failure("Error de autenticación desconocido.")
        }
    }

    // Función para re-autenticar al usuario antes de acciones sensibles (como borrar cuenta)
    suspend fun reautenticarUsuario(contrasena: String): Boolean {
        val user = auth.currentUser ?: return false
        val email = user.email ?: return false

        return try {
            val credential = EmailAuthProvider.getCredential(email, contrasena)
            user.reauthenticate(credential).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    // Función para registrar un nuevo usuario y su perfil en Firestore
    suspend fun registrarUsuario(usuario: Usuario, contrasena: String): RegistrationResult {
        return try {
            val authResult = auth.createUserWithEmailAndPassword(usuario.email, contrasena).await()
            val user = authResult.user!!
            user.sendEmailVerification().await()
            coleccionUsuarios.document(user.uid).set(usuario.copy(uid = user.uid)).await()
            RegistrationResult.Success(user)
        } catch (e: FirebaseAuthUserCollisionException) {
            RegistrationResult.EmailAlreadyInUse
        } catch (e: Exception) {
            RegistrationResult.Failure(e.localizedMessage ?: "Error desconocido.")
        }
    }

    // Función para enviar correo de recuperación de contraseña
    suspend fun enviarCorreoRecuperacion(email: String): Boolean {
        return try {
            auth.sendPasswordResetEmail(email).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    // Función para eliminar definitivamente al usuario y sus datos
    suspend fun eliminarCuenta(): DeleteAccountResult {
        return try {
            val user = auth.currentUser!!
            coleccionUsuarios.document(user.uid).delete().await()
            user.delete().await()
            DeleteAccountResult.Success
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            DeleteAccountResult.RequiresRecentLogin
        } catch (e: Exception) {
            DeleteAccountResult.Failure(e.localizedMessage ?: "Error desconocido.")
        }
    }

    // Función para obtener los datos de un usuario por su ID
    suspend fun getUsuario(uid: String): Usuario? {
        return try {
            coleccionUsuarios.document(uid).get().await().toObject(Usuario::class.java)
        } catch (e: Exception) {
            null
        }
    }

    // Función para obtener múltiples perfiles de usuario a la vez
    suspend fun getUsuarios(uids: List<String>): List<Usuario> {
        if (uids.isEmpty()) {
            return emptyList()
        }
        return try {
            coleccionUsuarios.whereIn("uid", uids).get().await().toObjects(Usuario::class.java)
        } catch (e: Exception) {
            emptyList()
        }
    }
    
    // Función para obtener la lista de todos los técnicos registrados
    suspend fun getTecnicos(): List<Usuario> {
        return try {
            coleccionUsuarios.whereEqualTo("esTecnico", true).get().await().toObjects(Usuario::class.java)
        } catch (e: Exception) {
            emptyList()
        }
    }

    // Función para crear el documento inicial de un usuario
    suspend fun crearDocumentoUsuario(usuario: Usuario) {
        try {
            coleccionUsuarios.document(usuario.uid).set(usuario).await()
        } catch (_: Exception) {}
    }

    // Función para actualizar datos específicos de un usuario
    suspend fun actualizarUsuario(uid: String, updates: Map<String, Any>): Boolean {
        return try {
            coleccionUsuarios.document(uid).update(updates).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    // Función para cerrar la sesión actual
    fun cerrarSesion() {
        auth.signOut()
    }

    // Función para obtener el usuario de Firebase Auth actual
    fun getUsuarioActual(): FirebaseUser? {
        return auth.currentUser
    }

    // Función para volver a enviar el correo de validación
    suspend fun reenviarCorreoVerificacion(): Boolean {
        return try {
            auth.currentUser?.sendEmailVerification()?.await()
            true
        } catch (e: Exception) {
            false
        }
    }

    // Función para obtener todas las solicitudes de reparación publicadas
    suspend fun getPublicacionesReparacion(): List<Reparacion> {
        return try {
            coleccionReparaciones
                .orderBy("fechaCreacion", Query.Direction.DESCENDING)
                .get()
                .await()
                .toObjects(Reparacion::class.java)
        } catch (e: Exception) {
            emptyList()
        }
    }

    // Función para obtener los detalles de una reparación específica
    suspend fun getReparacion(reparacionId: String): Reparacion? {
        return try {
            coleccionReparaciones.document(reparacionId).get().await().toObject(Reparacion::class.java)
        } catch (e: Exception) {
            null
        }
    }

    // Función para que un cliente publique una nueva solicitud de reparación
    suspend fun crearPublicacionReparacion(reparacion: Reparacion): Boolean {
        return try {
            val newDoc = coleccionReparaciones.document()
            coleccionReparaciones.document(newDoc.id).set(reparacion.copy(id = newDoc.id)).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    // Función para que un técnico se postule a una reparación
    suspend fun solicitarReparacion(reparacionId: String, tecnicoId: String): Boolean {
        return try {
            coleccionReparaciones.document(reparacionId).update("solicitudesTecnicos", FieldValue.arrayUnion(tecnicoId)).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    // Función para que el cliente elija a un técnico para su trabajo
    suspend fun asignarTecnicoAReparacion(reparacionId: String, tecnicoId: String): Boolean {
        return try {
            val updates = mapOf(
                "tecnicoAsignadoId" to tecnicoId,
                "fechaInicioReparacion" to Date()
            )
            coleccionReparaciones.document(reparacionId).update(updates).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    // Función para añadir una nueva nota de avance en la bitácora
    suspend fun anadirEntradaBitacora(reparacionId: String, entrada: EntradaBitacora): String? {
        return try {
            coleccionReparaciones.document(reparacionId).update("bitacora", FieldValue.arrayUnion(entrada)).await()
            null
        } catch (e: Exception) {
            e.message
        }
    }

    // Función para obtener el flujo de mensajes en tiempo real de un chat
    fun getMensajes(conversacionId: String): Flow<List<Mensaje>> {
        return coleccionConversaciones.document(conversacionId).collection("mensajes")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .snapshots()
            .map { snapshot -> snapshot.toObjects(Mensaje::class.java) }
    }

    // Función para enviar un mensaje nuevo en el chat
    suspend fun enviarMensaje(conversacionId: String, mensaje: Mensaje): Boolean {
        return try {
            val newDoc = coleccionConversaciones.document(conversacionId).collection("mensajes").document()
            newDoc.set(mensaje.copy(id = newDoc.id)).await()
            true
        } catch (e: Exception) {
            false
        }
    }
    
    // Función para subir varias imágenes a Firebase Storage
    suspend fun subirImagenes(uris: List<Uri>): List<String> {
        val imageUrls = mutableListOf<String>()
        if (uris.isEmpty()) {
            return emptyList()
        }
        try {
            for (uri in uris) {
                val storageRef = storage.reference.child("images/${UUID.randomUUID()}")
                val uploadTask = storageRef.putFile(uri).await()
                val downloadUrl = uploadTask.storage.downloadUrl.await().toString()
                imageUrls.add(downloadUrl)
            }
        } catch (e: Exception) {
            // Error al subir
        }
        return imageUrls
    }

    // Función para subir o actualizar la foto de perfil del usuario
    suspend fun subirFotoPerfil(uid: String, uri: Uri): String? {
        return try {
            val storageRef = storage.reference.child("perfiles/$uid/foto_perfil.jpg")
            val uploadTask = storageRef.putFile(uri).await()
            uploadTask.storage.downloadUrl.await().toString()
        } catch (e: Exception) {
            null
        }
    }

    // Función para cambiar el estado de una reparación (ej. de EN_PROGRESO a ENTREGADO)
    suspend fun actualizarEstadoReparacion(reparacionId: String, estado: String): Boolean {
        return try {
            coleccionReparaciones.document(reparacionId).update("estado", estado).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    // Función genérica para actualizar cualquier campo de una reparación
    suspend fun actualizarReparacion(reparacionId: String, updates: Map<String, Any>): Boolean {
        return try {
            coleccionReparaciones.document(reparacionId).update(updates).await()
            true
        } catch (e: Exception) {
            false
        }
    }

    // Función para guardar la reseña final del cliente
    suspend fun guardarReseñaEnReparacion(reparacionId: String, reseña: Reseña): Boolean {
        return try {
            coleccionReparaciones.document(reparacionId).update("reseña", reseña).await()
            true
        } catch (e: Exception) {
            false
        }
    }
}
"""
    },
    {
        "name": "LoginViewModel.kt",
        "description": "ViewModel para la pantalla de inicio de sesión. Gestiona el estado de los campos de email y contraseña, maneja la lógica de autenticación, y gestiona los diálogos para correo no verificado y recuperación de contraseña.",
        "content": """package com.example.proyectocompose.presentacion.login

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectocompose.procesamiento.ControladorSesion
import com.example.proyectocompose.procesamiento.LoginResult
import kotlinx.coroutines.launch

class LoginViewModel(private val controladorSesion: ControladorSesion) : ViewModel() {

    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var errorMessage by mutableStateOf<String?>(null)
    var isLoading by mutableStateOf(false)
    var loginSuccess by mutableStateOf(false)
    var showEmailNotVerifiedDialog by mutableStateOf(false)
    var resendEmailLoading by mutableStateOf(false)
    var resendEmailMessage by mutableStateOf<String?>(null)

    var showForgotPasswordDialog by mutableStateOf(false)
    var forgotPasswordLoading by mutableStateOf(false)
    var forgotPasswordMessage by mutableStateOf<String?>(null)


    fun onEmailChanged(newEmail: String) {
        email = newEmail
    }

    fun onPasswordChanged(newPassword: String) {
        password = newPassword
    }

    fun onLoginClicked() {
        if (email.isBlank() || password.isBlank()) {
            errorMessage = "Por favor, ingresa tu correo y contraseña."
            return
        }

        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            showEmailNotVerifiedDialog = false
            resendEmailMessage = null

            when (val result = controladorSesion.autenticarUsuario(email, password)) {
                is LoginResult.Success -> {
                    loginSuccess = true
                }
                is LoginResult.EmailNotVerified -> {
                    errorMessage = "Tu correo electrónico no ha sido verificado."
                    showEmailNotVerifiedDialog = true
                }
                is LoginResult.Failure -> {
                    errorMessage = result.error
                }
            }
            isLoading = false
        }
    }

    fun onResendVerificationEmailClicked() {
        viewModelScope.launch {
            resendEmailLoading = true
            resendEmailMessage = null
            val success = controladorSesion.reenviarCorreoVerificacion()
            if (success) {
                resendEmailMessage = "Correo de verificación reenviado."
            } else {
                resendEmailMessage = "Error al reenviar el correo."
            }
            resendEmailLoading = false
        }
    }
    
    fun onDismissEmailNotVerifiedDialog() {
        showEmailNotVerifiedDialog = false
    }

    fun onShowForgotPasswordDialog() {
        showForgotPasswordDialog = true
        forgotPasswordMessage = null
    }

    fun onDismissForgotPasswordDialog() {
        showForgotPasswordDialog = false
    }

    fun onForgotPasswordClicked(email: String) {
        viewModelScope.launch {
            forgotPasswordLoading = true
            forgotPasswordMessage = null
            val success = controladorSesion.enviarCorreoRecuperacion(email)
            if (success) {
                forgotPasswordMessage = "Se ha enviado un correo de recuperación a tu dirección."
            } else {
                forgotPasswordMessage = "Error al enviar el correo de recuperación."
            }
            forgotPasswordLoading = false
        }
    }
}
"""
    },
    {
        "name": "VentanaRegistro.kt",
        "description": "Define la interfaz de usuario (UI) para la pantalla de registro de nuevos usuarios. Contiene los campos de texto, checkboxes y menús desplegables para capturar la información del usuario.",
        "content": """package com.example.proyectocompose.presentacion.registro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.google.accompanist.flowlayout.FlowRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VentanaRegistro(
    navController: NavController,
    registroViewModel: RegistroViewModel = viewModel(factory = RegistroViewModelFactory())
) {
    val state = registroViewModel
    val fechaNacimientoPickerState = rememberDatePickerState()
    val context = LocalContext.current

    if (state.registrationSuccess) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("¡Registro exitoso!") },
            text = { Text("Se ha enviado un correo de verificación a tu dirección de correo electrónico. Por favor, verifica tu cuenta antes de iniciar sesión.") },
            confirmButton = {
                TextButton(onClick = { navController.popBackStack() }) {
                    Text("Aceptar")
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (state.mostrarDatePicker) {
            DatePickerDialog(
                onDismissRequest = { state.onShowDatePicker(false) },
                confirmButton = {
                    TextButton(onClick = { state.onFechaNacimientoSelected(fechaNacimientoPickerState.selectedDateMillis) }) {
                        Text("Aceptar")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { state.onShowDatePicker(false) }) { Text("Cancelar") }
                }
            ) {
                DatePicker(state = fechaNacimientoPickerState)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "Registro", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = state.username,
                onValueChange = { if (it.length <= 50 && !it.contains("\n")) state.onUsernameChanged(it) },
                label = { Text("Nombre de usuario") },
                modifier = Modifier.fillMaxWidth(),
                isError = state.errorMessage != null,
                enabled = !state.isLoading,
                keyboardOptions = KeyboardOptions.Default.copy(imeAction = ImeAction.Next),
                singleLine = true,
                supportingText = { Text("${state.username.length} / 50") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.email,
                onValueChange = { if (!it.contains("\n")) state.onEmailChanged(it) },
                label = { Text("Correo electrónico") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
                isError = state.errorMessage != null,
                enabled = !state.isLoading,
                singleLine = true
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.phoneNumber,
                onValueChange = { if (it.length <= 15 && !it.contains("\n")) state.onPhoneNumberChanged(it) },
                label = { Text("Número de teléfono") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading,
                singleLine = true,
                supportingText = { Text("${state.phoneNumber.length} / 15") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.password,
                onValueChange = { if (!it.contains("\n")) state.onPasswordChanged(it) },
                label = { Text("Contraseña") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
                isError = state.errorMessage?.contains("contraseñas") == true,
                enabled = !state.isLoading,
                singleLine = true
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.confirmPassword,
                onValueChange = { if (!it.contains("\n")) state.onConfirmPasswordChanged(it) },
                label = { Text("Confirmar contraseña") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
                isError = state.errorMessage?.contains("contraseñas") == true,
                enabled = !state.isLoading,
                singleLine = true
            )
            Spacer(modifier = Modifier.height(8.dp))

            Box {
                OutlinedTextField(
                    value = state.fechaNacimiento ?: "",
                    onValueChange = {},
                    label = { Text("Fecha de nacimiento") },
                    enabled = false,
                    modifier = Modifier.fillMaxWidth()
                )
                Box(modifier = Modifier.matchParentSize().clickable(!state.isLoading) { state.onShowDatePicker(true) })
            }
            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = state.esTecnico, onCheckedChange = { state.onEsTecnicoChanged(it) }, enabled = !state.isLoading)
                Text(text = "¿Eres técnico? Regístrate como uno")
            }

            AnimatedVisibility(visible = state.esTecnico) {
                Column {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Selecciona tus especialidades:", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    FlowRow(mainAxisSpacing = 8.dp, crossAxisSpacing = 8.dp) {
                        state.especialidadesDisponibles.forEach { esp ->
                            FilterChip(
                                selected = state.especialidadesSeleccionadas.contains(esp),
                                onClick = { state.onEspecialidadToggle(esp) },
                                label = { Text(esp) },
                                leadingIcon = if (state.especialidadesSeleccionadas.contains(esp)) {
                                    { Icon(Icons.Default.Done, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                                } else null,
                                enabled = !state.isLoading
                            )
                        }
                    }

                    AnimatedVisibility(visible = state.especialidadesSeleccionadas.contains("Otro")) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = state.otraEspecialidad,
                                onValueChange = { if (it.length <= 50 && !it.contains("\n")) state.onOtraEspecialidadChanged(it) },
                                label = { Text("Especifica tu especialidad") },
                                modifier = Modifier.fillMaxWidth(),
                                isError = state.errorMessage != null && state.especialidadesSeleccionadas.contains("Otro") && state.otraEspecialidad.isBlank(),
                                singleLine = true,
                                supportingText = { Text("${state.otraEspecialidad.length} / 50") }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    ExposedDropdownMenuBox(expanded = state.aniosExperienciaMenuExpanded, onExpandedChange = { if(!state.isLoading) state.onAniosExperienciaMenuExpanded() }) {
                        OutlinedTextField(
                            value = state.aniosExperiencia,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Años de experiencia") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = state.aniosExperienciaMenuExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                            isError = state.errorMessage != null && state.esTecnico && state.aniosExperiencia.isBlank(),
                            enabled = !state.isLoading
                        )
                        ExposedDropdownMenu(expanded = state.aniosExperienciaMenuExpanded, onDismissRequest = { state.onAniosExperienciaMenuDismiss() }) {
                            state.aniosExperienciaDisponibles.forEach { selectionOption ->
                                DropdownMenuItem(text = { Text(selectionOption) }, onClick = { state.onAniosExperienciaChanged(selectionOption) })
                            }
                        }
                    }
                }
            }

            state.errorMessage?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = it, color = Color.Red, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(onClick = { state.onRegisterClicked() }, modifier = Modifier.fillMaxWidth(), enabled = !state.isLoading) {
                Text("Registrarse")
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = { navController.popBackStack() }, modifier = Modifier.fillMaxWidth(), enabled = !state.isLoading) {
                Text("¿Ya tienes cuenta? Inicia sesión")
            }
        }

        if (state.isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }
    }
}
"""
    },
    {
        "name": "BitacoraViewModel.kt",
        "description": "ViewModel para la pantalla de la bitácora de una reparación. Gestiona el estado de la UI, como los detalles de la reparación, la creación de nuevas entradas y el envío de la reseña final.",
        "content": """package com.example.proyectocompose.presentacion.bitacora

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
"""
    },
    {
        "name": "MenúInicial.kt",
        "description": "Define la pantalla principal de la aplicación después del inicio de sesión. Configura un Scaffold con una barra de navegación inferior y un NavHost para navegar entre las secciones principales (Reparaciones, Explorar, Perfil). También gestiona la visibilidad del botón de acción flotante.",
        "content": """package com.example.proyectocompose.presentacion

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.proyectocompose.persistencia.model.Reparacion
import com.example.proyectocompose.persistencia.model.Usuario
import com.example.proyectocompose.presentacion.bitacora.PantallaBitacora
import com.example.proyectocompose.presentacion.explorar.ExplorarViewModel
import com.example.proyectocompose.presentacion.explorar.ExplorarViewModelFactory
import com.example.proyectocompose.presentacion.explorar.PantallaDetalleTecnico
import com.example.proyectocompose.presentacion.perfil.PantallaPerfil
import com.example.proyectocompose.presentacion.reparaciones.ChatScreen
import com.example.proyectocompose.presentacion.reparaciones.CrearReparacionScreen
import com.example.proyectocompose.presentacion.reparaciones.ReparacionesViewModel
import com.example.proyectocompose.presentacion.reparaciones.ReparacionesViewModelFactory
import com.google.accompanist.flowlayout.FlowRow
import java.text.SimpleDateFormat
import java.util.Locale

// Elementos de navegación de la barra inferior
sealed class BottomNavItem(val route: String, val icon: ImageVector, val label: String) {
    object Reparaciones : BottomNavItem("reparaciones", Icons.Filled.Build, "Reparaciones")
    object Explorar : BottomNavItem("explorar", Icons.Filled.Search, "Explorar")
    object Perfil : BottomNavItem("perfil", Icons.Filled.Person, "Perfil")
}

// Pantalla contenedora con navegación inferior y botón de crear (solo clientes)
@Composable
fun MenuInicial(navController: NavController, reparacionesViewModel: ReparacionesViewModel = viewModel(factory = ReparacionesViewModelFactory())) {
    val innerNavController = rememberNavController()
    var showIncompleteProfileDialog by remember { mutableStateOf(false) }

    // Refrescar datos al entrar
    LaunchedEffect(key1 = Unit) {
        reparacionesViewModel.refrescar()
    }

    // Diálogo informativo si el perfil no está completo al querer publicar
    if (showIncompleteProfileDialog) {
        AlertDialog(
            onDismissRequest = { showIncompleteProfileDialog = false },
            title = { Text("Perfil Incompleto") },
            text = { Text("Para poder publicar una solicitud de reparación, primero debes completar todos tus datos personales en la sección de Perfil.") },
            confirmButton = {
                Button(onClick = {
                    showIncompleteProfileDialog = false
                    innerNavController.navigate(BottomNavItem.Perfil.route) {
                        popUpTo(innerNavController.graph.findStartDestination().id)
                        launchSingleTop = true
                    }
                }) {
                    Text("Ir al Perfil")
                }
            },
            dismissButton = {
                TextButton(onClick = { showIncompleteProfileDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        bottomBar = { BottomNavigationBar(navController = innerNavController) },
        floatingActionButton = {
            val navBackStackEntry by innerNavController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route
            // Mostrar botón de "+" solo en reparaciones y si no eres técnico
            if (currentRoute == BottomNavItem.Reparaciones.route && !reparacionesViewModel.esTecnico) {
                FloatingActionButton(onClick = { 
                    if (reparacionesViewModel.perfilCompleto) {
                        innerNavController.navigate("crear_reparacion")
                    } else {
                        showIncompleteProfileDialog = true
                    }
                }) {
                    Icon(Icons.Filled.Add, contentDescription = "Crear reparación")
                }
            }
        }
    ) { innerPadding ->
        // Definición de todas las rutas de navegación interna
        NavHost(
            navController = innerNavController,
            startDestination = BottomNavItem.Reparaciones.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(BottomNavItem.Reparaciones.route) { PantallaReparaciones(navController = innerNavController, viewModel = reparacionesViewModel) }
            composable(BottomNavItem.Explorar.route) { PantallaExplorar(navController = innerNavController) }
            composable(
                route = "detalle_tecnico/{tecnicoId}",
                arguments = listOf(navArgument("tecnicoId") { type = NavType.StringType })
            ) { 
                PantallaDetalleTecnico(navController = innerNavController)
            }
            composable(BottomNavItem.Perfil.route) {
                PantallaPerfil(mainNavController = navController)
            }
            composable("crear_reparacion") {
                CrearReparacionScreen(navController = innerNavController)
            }
            composable(
                route = "chat/{reparacionId}",
                arguments = listOf(navArgument("reparacionId") { type = NavType.StringType })
            ) {
                ChatScreen()
            }
            composable(
                route = "bitacora/{reparacionId}",
                arguments = listOf(navArgument("reparacionId") { type = NavType.StringType })
            ) {
                PantallaBitacora()
            }
        }
    }
}

// Barra de navegación inferior
@Composable
fun BottomNavigationBar(navController: NavHostController) {
    val items = listOf(BottomNavItem.Reparaciones, BottomNavItem.Explorar, BottomNavItem.Perfil)

    NavigationBar {
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route

        items.forEach { item ->
            NavigationBarItem(
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label) },
                selected = currentRoute == item.route,
                onClick = {
                    navController.navigate(item.route) {
                        popUpTo(navController.graph.findStartDestination().id)
                        launchSingleTop = true
                    }
                }
            )
        }
    }
}

// Pantalla que lista las reparaciones asignadas o publicadas
@Composable
fun PantallaReparaciones(navController: NavHostController, viewModel: ReparacionesViewModel) {
    val reparaciones = if (viewModel.esTecnico) {
        // Técnicos ven lo asignado o sin asignar
        viewModel.reparaciones.filter { it.tecnicoAsignadoId == null || it.tecnicoAsignadoId == viewModel.usuario?.uid }
    } else {
        // Clientes ven solo sus propias solicitudes
        viewModel.reparaciones.filter { it.userId == viewModel.usuario?.uid }
    }

    // Diálogo para asignar técnico
    if (viewModel.reparacionParaAsignar != null) {
        AsignarTecnicoDialog(
            tecnicos = viewModel.solicitudesDeTecnicos,
            onDismiss = { viewModel.onDismissDialog() },
            onTecnicoSelected = { tecnicoId ->
                viewModel.onTecnicoAsignado(viewModel.reparacionParaAsignar!!.id, tecnicoId)
            }
        )
    }

    if (viewModel.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else if (reparaciones.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = if (viewModel.esTecnico) "No hay reparaciones disponibles." else "No has publicado ninguna solicitud.")
        }
    } else {
        LazyColumn(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(reparaciones) { reparacion ->
                ReparacionCard(reparacion = reparacion, viewModel = viewModel, navController = navController)
            }
        }
    }
}

// Tarjeta individual para cada reparación con barra de progreso
@Composable
fun ReparacionCard(reparacion: Reparacion, viewModel: ReparacionesViewModel, navController: NavHostController) {
    val dateFormatter = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Lógica para calcular el progreso visual de la reparación
            val etapas = listOf("Asignado", "En diagnóstico", "Esperando piezas", "En reparación", "Reparado", "Entregado")
            val ultimaEtapa = reparacion.bitacora.maxByOrNull { it.timestamp ?: java.util.Date(0) }?.etapa ?: "Asignado"
            val indexEtapa = etapas.indexOf(ultimaEtapa).coerceAtLeast(0)
            val progreso = (indexEtapa + 1).toFloat() / etapas.size

            // Mostrar progreso solo si hay un técnico trabajando
            if (reparacion.tecnicoAsignadoId != null && !viewModel.esTecnico) {
                Text(text = "Progreso: $ultimaEtapa", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                LinearProgressIndicator(
                    progress = { progreso },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                
                // Mostrar fecha estimada si el técnico la definió
                reparacion.fechaEstimadaEntrega?.let {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                        Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Entrega estimada: ${dateFormatter.format(it)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Carrusel de imágenes del problema
            if (reparacion.imagenes.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(reparacion.imagenes) { imageString ->
                        val imageBitmap = remember(imageString) {
                            try {
                                val bytes = android.util.Base64.decode(imageString, android.util.Base64.DEFAULT)
                                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size).asImageBitmap()
                            } catch (e: Exception) { null }
                        }
                        imageBitmap?.let {
                            Image(bitmap = it, contentDescription = null, modifier = Modifier.size(100.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Text(text = reparacion.titulo, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = reparacion.descripcion)
            Spacer(modifier = Modifier.height(8.dp))

            // Botones según el rol (Técnico o Cliente)
            if (viewModel.esTecnico) {
                if (reparacion.tecnicoAsignadoId == viewModel.usuario?.uid) {
                    Row {
                        Button(onClick = { navController.navigate("chat/${reparacion.id}") }) {
                            Text("Abrir Chat")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = { navController.navigate("bitacora/${reparacion.id}") }) {
                            Text("Ver Bitácora")
                        }
                    }
                } else {
                    val haSolicitado = reparacion.solicitudesTecnicos.contains(viewModel.usuario?.uid)
                    Button(onClick = { viewModel.onSolicitarReparacionClicked(reparacion.id) }, enabled = !haSolicitado) {
                        Text(if (haSolicitado) "Solicitud enviada" else "Solicitar reparación")
                    }
                }
            } else {
                if (reparacion.tecnicoAsignadoId != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Técnico asignado")
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = { navController.navigate("chat/${reparacion.id}") }) {
                            Icon(Icons.Default.Chat, contentDescription = "Abrir chat")
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = { navController.navigate("bitacora/${reparacion.id}") }) {
                            Text("Ver Bitácora")
                        }
                    }
                } else {
                    if (reparacion.solicitudesTecnicos.isNotEmpty()) {
                        Button(onClick = { viewModel.onVerSolicitudesClicked(reparacion) }) {
                            Text("Ver solicitudes (${reparacion.solicitudesTecnicos.size})")
                        }
                    } else {
                        Text("Aún no hay solicitudes de técnicos.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }
            }
        }
    }
}

// Diálogo para que el cliente elija un técnico de la lista de postulados
@Composable
fun AsignarTecnicoDialog(
    tecnicos: List<Usuario>,
    onDismiss: () -> Unit,
    onTecnicoSelected: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Asignar Técnico") },
        text = {
            if (tecnicos.isEmpty()) {
                Text("Cargando técnicos...")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tecnicos) { tecnico ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(tecnico.nombre)
                            Button(onClick = { onTecnicoSelected(tecnico.uid) }) {
                                Text("Asignar")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

// Pantalla principal de búsqueda de técnicos con buscador por nombre o especialidad
@Composable
fun PantallaExplorar(navController: NavController, viewModel: ExplorarViewModel = viewModel(factory = ExplorarViewModelFactory())) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Barra de búsqueda en la parte superior
        OutlinedTextField(
            value = viewModel.searchQuery,
            onValueChange = { viewModel.onSearchQueryChanged(it) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            placeholder = { Text("Buscar técnico o especialidad...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (viewModel.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Limpiar")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        if (viewModel.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (viewModel.tecnicosFiltrados.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = if(viewModel.searchQuery.isEmpty()) "No hay técnicos disponibles." else "No se encontraron técnicos.")
            }
        } else {
            LazyColumn(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items(viewModel.tecnicosFiltrados) { tecnico ->
                    TecnicoCard(tecnico = tecnico, onClick = {
                        navController.navigate("detalle_tecnico/${tecnico.uid}")
                    })
                }
            }
        }
    }
}

// Tarjeta que muestra un resumen del técnico en la lista de explorar
@Composable
fun TecnicoCard(tecnico: Usuario, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = tecnico.nombre, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = "Especialidades:", style = MaterialTheme.typography.labelMedium)
            FlowRow(mainAxisSpacing = 8.dp, crossAxisSpacing = 8.dp) {
                tecnico.especialidades.forEach { especialidad ->
                    SuggestionChip(onClick = {}, label = { Text(especialidad) })
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "Experiencia: ${tecnico.añosExperiencia}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun MenuInicialPreview() {
    MenuInicial(navController = rememberNavController())
}
"""
    },
    {
        "name": "RegistroViewModel.kt",
        "description": "ViewModel para la pantalla de registro de usuarios. Maneja el estado de los campos del formulario, la validación de datos (contraseña, email, edad, etc.) y la lógica para registrar un nuevo usuario, con campos adicionales si se registra como técnico.",
        "content": """package com.example.proyectocompose.presentacion.registro

import android.util.Patterns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectocompose.persistencia.model.Usuario
import com.example.proyectocompose.procesamiento.ControladorSesion
import com.example.proyectocompose.procesamiento.RegistrationResult
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class RegistroViewModel(private val controladorSesion: ControladorSesion) : ViewModel() {

    var isLoading by mutableStateOf(false)
    var registrationSuccess by mutableStateOf(false)
    var username by mutableStateOf("")
    var email by mutableStateOf("")
    var phoneNumber by mutableStateOf("")
    var password by mutableStateOf("")
    var confirmPassword by mutableStateOf("")
    var errorMessage by mutableStateOf<String?>(null)
    var esTecnico by mutableStateOf(false)
    
    // Cambio a lista para soportar múltiples especialidades
    val especialidadesSeleccionadas = mutableStateListOf<String>()
    val especialidadesDisponibles = listOf("Móviles", "Computadoras", "Línea Blanca", "Televisores", "Otro")
    var especialidadMenuExpanded by mutableStateOf(false)
    var otraEspecialidad by mutableStateOf("")
    
    val aniosExperienciaDisponibles = listOf("Menos de 1 año", "1-2 años", "3-5 años", "6-10 años", "Más de 10 años")
    var aniosExperiencia by mutableStateOf("")
    var aniosExperienciaMenuExpanded by mutableStateOf(false)
    
    var fechaNacimiento by mutableStateOf<String?>(null)
    private var fechaNacimientoMillis by mutableStateOf<Long?>(null)
    var mostrarDatePicker by mutableStateOf(false)

    fun onUsernameChanged(newUsername: String) { username = newUsername }
    fun onEmailChanged(newEmail: String) { email = newEmail }
    fun onPhoneNumberChanged(newPhoneNumber: String) { phoneNumber = newPhoneNumber }
    fun onPasswordChanged(newPassword: String) { password = newPassword }
    fun onConfirmPasswordChanged(newConfirmPassword: String) { confirmPassword = newConfirmPassword }

    fun onEsTecnicoChanged(isTecnico: Boolean) {
        esTecnico = isTecnico
        if (!isTecnico) {
            especialidadesSeleccionadas.clear()
            otraEspecialidad = ""
            aniosExperiencia = ""
        }
    }

    fun onEspecialidadToggle(esp: String) {
        if (especialidadesSeleccionadas.contains(esp)) {
            especialidadesSeleccionadas.remove(esp)
        } else {
            especialidadesSeleccionadas.add(esp)
        }
        especialidadMenuExpanded = false
    }

    fun onOtraEspecialidadChanged(newOtraEspecialidad: String) { otraEspecialidad = newOtraEspecialidad }
    fun onEspecialidadMenuDismiss() { especialidadMenuExpanded = false }
    fun onEspecialidadMenuExpanded() { especialidadMenuExpanded = true }

    fun onAniosExperienciaChanged(newAnios: String) {
        aniosExperiencia = newAnios
        aniosExperienciaMenuExpanded = false
    }

    fun onAniosExperienciaMenuDismiss() { aniosExperienciaMenuExpanded = false }
    fun onAniosExperienciaMenuExpanded() { aniosExperienciaMenuExpanded = true }

    fun onShowDatePicker(show: Boolean) { mostrarDatePicker = show }

    fun onFechaNacimientoSelected(millis: Long?) {
        fechaNacimientoMillis = millis
        millis?.let {
            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            fechaNacimiento = sdf.format(Date(it))
        }
        mostrarDatePicker = false
    }

    fun onRegisterClicked() {
        if (!validateFields()) return

        viewModelScope.launch {
            isLoading = true
            val listaFinal = especialidadesSeleccionadas.toMutableList()
            if (listaFinal.contains("Otro") && otraEspecialidad.isNotBlank()) {
                listaFinal.remove("Otro")
                listaFinal.add(otraEspecialidad)
            }
            
            val usuario = Usuario(
                nombre = username,
                email = email,
                telefono = phoneNumber,
                fechaNacimiento = fechaNacimiento ?: "",
                esTecnico = esTecnico,
                especialidades = listaFinal,
                añosExperiencia = if (esTecnico) aniosExperiencia else ""
            )

            when (val result = controladorSesion.registrarUsuario(usuario, password)) {
                is RegistrationResult.Success -> registrationSuccess = true
                is RegistrationResult.EmailAlreadyInUse -> errorMessage = "El correo electrónico ya está en uso."
                is RegistrationResult.Failure -> errorMessage = result.error
            }
            isLoading = false
        }
    }

    private fun validateFields(): Boolean {
        errorMessage = null
        if (password.length < 8 || password.length > 12) {
            errorMessage = "La contraseña debe tener entre 8 y 12 caracteres."
            return false
        }
        if (password != confirmPassword) {
            errorMessage = "Las contraseñas no coinciden."
            return false
        }
        if (username.isBlank() || email.isBlank() || password.isBlank() || fechaNacimiento == null) {
            errorMessage = "Por favor, completa todos los campos obligatorios."
            return false
        }
        if (!Patterns.PHONE.matcher(phoneNumber).matches()) {
            errorMessage = "El formato del número de teléfono no es válido."
            return false
        }
        fechaNacimientoMillis?.let {
            val dob = Calendar.getInstance()
            dob.timeInMillis = it
            val today = Calendar.getInstance()
            var age = today.get(Calendar.YEAR) - dob.get(Calendar.YEAR)
            if (today.get(Calendar.DAY_OF_YEAR) < dob.get(Calendar.DAY_OF_YEAR)) {
                age--
            }
            if (age < 18) {
                errorMessage = "Debes ser mayor de 18 años para registrarte."
                return false
            }
        }
        if (esTecnico) {
            if (especialidadesSeleccionadas.isEmpty() || aniosExperiencia.isBlank()) {
                errorMessage = "Como técnico, debes indicar al menos una especialidad."
                return false
            }
            if (especialidadesSeleccionadas.contains("Otro") && otraEspecialidad.isBlank()) {
                errorMessage = "Debes especificar tu especialidad en el campo 'Otro'."
                return false
            }
        }
        return true
    }
}
"""
    },
    {
        "name": "MenúInicial.kt",
        "description": "Define la pantalla principal de la aplicación después del inicio de sesión. Configura un Scaffold con una barra de navegación inferior y un NavHost para navegar entre las secciones principales (Reparaciones, Explorar, Perfil). También gestiona la visibilidad del botón de acción flotante.",
        "content": """package com.example.proyectocompose.presentacion.perfil

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import coil.compose.rememberAsyncImagePainter
import com.google.accompanist.flowlayout.FlowRow

// Pantalla principal para visualizar y editar el perfil del usuario
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaPerfil(
    mainNavController: NavController,
    viewModel: PerfilViewModel = viewModel(factory = PerfilViewModelFactory())
) {
    val state = viewModel
    var showDialog by remember { mutableStateOf(false) }
    var experienceExpanded by remember { mutableStateOf(false) }
    
    // Gestión del selector de fecha de nacimiento
    val datePickerState = rememberDatePickerState()

    if (state.showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { state.onShowDatePicker(false) },
            confirmButton = {
                TextButton(onClick = { state.onFechaNacimientoSelected(datePickerState.selectedDateMillis) }) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { state.onShowDatePicker(false) }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Diálogos de confirmación para borrar cuenta
    if (state.showDeleteAccountDialog) {
        DeleteAccountDialog(
            onDismiss = { state.onDismissDeleteAccountDialog() },
            onConfirm = { state.onConfirmDeleteAccount() }
        )
    }

    // Re-autenticación por seguridad
    if (state.showReauthenticationDialog) {
        ReauthenticationDialog(
            onDismiss = { state.onDismissReauthenticationDialog() },
            onConfirm = { password -> viewModel.onReauthenticateAndDelete(password) },
            isLoading = state.isLoading,
            errorMessage = state.reauthenticationError
        )
    }

    // Navegación al cerrar sesión
    LaunchedEffect(state.logoutSuccess) {
        if (state.logoutSuccess) {
            mainNavController.navigate("inicio") { popUpTo(0) { inclusive = true } }
        }
    }

    // Pantalla de carga inicial
    if (state.isLoading && state.usuario == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    // Diálogo para que técnicos añadan nuevas especialidades
    if (showDialog) {
        AddEspecialidadDialog(
            onDismiss = { showDialog = false },
            onEspecialidadSelected = { 
                viewModel.onEspecialidadAdded(it)
                showDialog = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val usuario = state.usuario
        
        // Sección de Foto de Perfil (Solo lectura según lo solicitado)
        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
                .background(Color.Gray)
                .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
        ) {
            Image(
                painter = rememberAsyncImagePainter(model = usuario?.fotoUrl.takeIf { !it.isNullOrEmpty() } ?: R.drawable.ic_launcher_foreground),
                contentDescription = "Foto de perfil",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        usuario?.let { user ->
            // Campo de Nombre con límite de caracteres
            OutlinedTextField(
                value = user.nombre, 
                onValueChange = { if (it.length <= 50 && !it.contains("\n")) viewModel.onNombreChanged(it) }, 
                label = { Text("Nombre") }, 
                modifier = Modifier.fillMaxWidth(), 
                enabled = state.isEditing,
                singleLine = true,
                supportingText = { if(state.isEditing) Text("${user.nombre.length} / 50") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            
            // Campo de Teléfono con teclado numérico
            OutlinedTextField(
                value = user.telefono, 
                onValueChange = { if (it.length <= 15 && !it.contains("\n")) viewModel.onTelefonoChanged(it) }, 
                label = { Text("Teléfono") }, 
                modifier = Modifier.fillMaxWidth(), 
                enabled = state.isEditing,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                supportingText = { if(state.isEditing) Text("${user.telefono.length} / 15") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            
            // Email (No editable por seguridad)
            OutlinedTextField(value = user.email, onValueChange = {}, label = { Text("Email") }, modifier = Modifier.fillMaxWidth(), enabled = false)
            Spacer(modifier = Modifier.height(8.dp))
            
            // Selector de Fecha de Nacimiento
            Box {
                OutlinedTextField(
                    value = user.fechaNacimiento,
                    onValueChange = {},
                    label = { Text("Fecha de nacimiento") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = false
                )
                if (state.isEditing) {
                    Box(modifier = Modifier.matchParentSize().clickable { state.onShowDatePicker(true) })
                }
            }

            // Sección exclusiva para Técnicos
            AnimatedVisibility(visible = user.esTecnico) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Especialidades:", style = MaterialTheme.typography.titleMedium)
                        if (state.isEditing) {
                            IconButton(onClick = { showDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = "Añadir especialidad")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Mostrar lista de habilidades/especialidades
                    FlowRow(mainAxisSpacing = 8.dp, crossAxisSpacing = 8.dp) {
                        user.especialidades.forEach { especialidad ->
                            EspecialidadChip(especialidad = especialidad, isEditing = state.isEditing) {
                                viewModel.onEspecialidadRemoved(especialidad)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Selector de Años de Experiencia
                    ExposedDropdownMenuBox(
                        expanded = experienceExpanded && state.isEditing,
                        onExpandedChange = { if (state.isEditing) experienceExpanded = !experienceExpanded }
                    ) {
                        OutlinedTextField(
                            value = user.añosExperiencia,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Años de experiencia") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = experienceExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                            enabled = state.isEditing
                        )
                        ExposedDropdownMenu(
                            expanded = experienceExpanded && state.isEditing,
                            onDismissRequest = { experienceExpanded = false }
                        ) {
                            state.aniosExperienciaDisponibles.forEach { selectionOption ->
                                DropdownMenuItem(
                                    text = { Text(selectionOption) },
                                    onClick = {
                                        viewModel.onAniosExperienciaChanged(selectionOption)
                                        experienceExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Botones de acción: Guardar, Editar, Cancelar
        if (state.isEditing) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.onGuardarClicked() }, modifier = Modifier.weight(1f)) { Text("Guardar") }
                OutlinedButton(onClick = { viewModel.onEditToggle() }, modifier = Modifier.weight(1f)) { Text("Cancelar") }
            }
        } else {
            Button(onClick = { viewModel.onEditToggle() }, modifier = Modifier.fillMaxWidth()) { Text("Editar Perfil") }
        }

        Spacer(modifier = Modifier.height(8.dp))
        
        // Botón para cerrar sesión
        Button(onClick = { viewModel.onCerrarSesionClicked() }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
            Text("Cerrar Sesión")
        }
        Spacer(modifier = Modifier.height(8.dp))
        
        // Opción para eliminar cuenta definitivamente
        TextButton(onClick = { viewModel.onDeleteAccountClicked() }) {
            Text("Eliminar cuenta", color = MaterialTheme.colorScheme.error)
        }
    }
}

// Componente visual para mostrar cada especialidad como una etiqueta
@Composable
fun EspecialidadChip(especialidad: String, isEditing: Boolean, onRemove: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(text = especialidad)
            if (isEditing) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Eliminar",
                    modifier = Modifier.size(16.dp).clickable { onRemove() }
                )
            }
        }
    }
}

// Diálogo para añadir especialidades personalizadas o predefinidas
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEspecialidadDialog(onDismiss: () -> Unit, onEspecialidadSelected: (String) -> Unit) {
    val especialidadesDisponibles = listOf("Móviles", "Computadoras", "Línea Blanca", "Televisores", "Otro")
    var selectedEspecialidad by remember { mutableStateOf(especialidadesDisponibles.first()) }
    var otraEspecialidadText by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Añadir Especialidad", style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(16.dp))

                ExposedDropdownMenuBox(
                    expanded = expanded, 
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        value = selectedEspecialidad,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Selecciona una opción") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = expanded, 
                        onDismissRequest = { expanded = false }
                    ) {
                        especialidadesDisponibles.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item) }, 
                                onClick = { 
                                    selectedEspecialidad = item
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                if (selectedEspecialidad == "Otro") {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = otraEspecialidadText,
                        onValueChange = { if (it.length <= 50 && !it.contains("\n")) otraEspecialidadText = it },
                        label = { Text("Especifica tu especialidad") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        supportingText = { Text("${otraEspecialidadText.length} / 50") }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancelar") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = {
                        val finalEspecialidad = if (selectedEspecialidad == "Otro") otraEspecialidadText else selectedEspecialidad
                        if (finalEspecialidad.isNotBlank()) {
                            onEspecialidadSelected(finalEspecialidad)
                        }
                    }) { Text("Añadir") }
                }
            }
        }
    }
}

// Ventana de confirmación para borrado de cuenta
@Composable
fun DeleteAccountDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Eliminar cuenta") },
        text = { Text("¿Estás seguro de que quieres eliminar tu cuenta? Esta acción es irreversible.") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Eliminar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

// Ventana de seguridad para pedir contraseña antes de borrar cuenta
@Composable
fun ReauthenticationDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    isLoading: Boolean,
    errorMessage: String?
) {
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Se requiere autenticación") },
        text = {
            Column {
                Text("Por seguridad, ingresa tu contraseña para continuar.")
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { if (!it.contains("\n")) password = it },
                    label = { Text("Contraseña") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    isError = errorMessage != null,
                    singleLine = true
                )
                errorMessage?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(password) }, enabled = !isLoading && password.isNotBlank()) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                } else {
                    Text("Confirmar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (!isLoading) onDismiss() }) {
                Text("Cancelar")
            }
        }
    )
}


@Preview
@Composable
fun PantallaPerfilPreview() {
    PantallaPerfil(mainNavController = rememberNavController())
}
"""
    },
    {
        "name": "ExplorarViewModel.kt",
        "description": "ViewModel para la pantalla 'Explorar'. Se encarga de obtener la lista completa de técnicos desde Firestore y proporciona la funcionalidad para filtrar esta lista en tiempo real según una consulta de búsqueda introducida por el usuario.",
        "content": """package com.example.proyectocompose.presentacion.explorar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.proyectocompose.persistencia.model.Usuario
import com.example.proyectocompose.procesamiento.ControladorSesion
import kotlinx.coroutines.launch

class ExplorarViewModel(private val controladorSesion: ControladorSesion) : ViewModel() {

    private var todosLosTecnicos by mutableStateOf<List<Usuario>>(emptyList())
    var tecnicosFiltrados by mutableStateOf<List<Usuario>>(emptyList())
    var isLoading by mutableStateOf(true)
    var searchQuery by mutableStateOf("")

    init {
        cargarTecnicos()
    }

    private fun cargarTecnicos() {
        viewModelScope.launch {
            isLoading = true
            todosLosTecnicos = controladorSesion.getTecnicos()
            tecnicosFiltrados = todosLosTecnicos
            isLoading = false
        }
    }

    // Función para filtrar los técnicos por nombre o especialidad
    fun onSearchQueryChanged(query: String) {
        searchQuery = query
        tecnicosFiltrados = if (query.isBlank()) {
            todosLosTecnicos
        } else {
            todosLosTecnicos.filter { tecnico ->
                tecnico.nombre.contains(query, ignoreCase = true) ||
                tecnico.especialidades.any { it.contains(query, ignoreCase = true) }
            }
        }
    }
}
"""
    },
    {
        "name": "CrearReparacionScreen.kt",
        "description": "Define la interfaz de usuario (UI) para crear una nueva solicitud de reparación. Incluye campos de texto para el título, descripción, y la funcionalidad para añadir imágenes.",
        "content": """package com.example.proyectocompose.presentacion.reparaciones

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
"""
    }
]

def create_word_report(files_data):
    """
    Genera un documento de Word con el nombre, contenido y descripción de cada archivo de código,
    con formato Arial 10.
    """
    try:
        # Ruta del escritorio especificada por el usuario

        # Crear un nuevo documento de Word
        doc = Document()

        for file_info in files_data:
            # 1. Nombre del código
            p_name = doc.add_paragraph()
            run_name_label = p_name.add_run('Nombre del código: ')
            run_name_label.bold = True
            run_name_label.font.name = 'Arial'
            run_name_label.font.size = Pt(10)
            
            run_name = p_name.add_run(file_info["name"])
            run_name.font.name = 'Arial'
            run_name.font.size = Pt(10)

            # 2. Contenido del código
            p_content = doc.add_paragraph()
            run_content = p_content.add_run(file_info["content"])
            run_content.font.name = 'Arial'
            run_content.font.size = Pt(10)

            # 3. Descripción de la función del código en el proyecto
            p_desc = doc.add_paragraph()
            run_desc_label = p_desc.add_run('Descripción de la función del código en el proyecto: ')
            run_desc_label.bold = True
            run_desc_label.font.name = 'Arial'
            run_desc_label.font.size = Pt(10)

            run_desc = p_desc.add_run(file_info["description"])
            run_desc.font.name = 'Arial'
            run_desc.font.size = Pt(10)

            # Salto de página para el siguiente archivo
            doc.add_page_break()

        # Guardar el documento
        doc.save(doc_path)
        return doc_path
    except Exception as e:
        return f"Ocurrió un error: {e}"

# --- Ejecución del script ---
if __name__ == "__main__":
    print("Generando el reporte de código en un documento de Word...")
    result_path = create_word_report(code_files)
    print(f"¡Éxito! El reporte ha sido guardado en: {result_path}")
