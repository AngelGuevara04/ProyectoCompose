package com.example.proyectocompose.procesamiento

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