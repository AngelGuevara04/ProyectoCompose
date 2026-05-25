package com.example.proyectocompose.presentacion.registro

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