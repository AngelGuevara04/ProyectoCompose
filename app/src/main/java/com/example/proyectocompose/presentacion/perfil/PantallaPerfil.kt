package com.example.proyectocompose.presentacion.perfil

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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import coil.compose.rememberAsyncImagePainter
import com.example.proyectocompose.R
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
