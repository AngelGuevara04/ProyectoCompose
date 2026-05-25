package com.example.proyectocompose.presentacion.login

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController

@Composable
fun VentanaInicioDeSesion(
    navController: NavController,
    loginViewModel: LoginViewModel = viewModel(factory = LoginViewModelFactory())
) {
    val state = loginViewModel

    LaunchedEffect(state.loginSuccess) {
        if (state.loginSuccess) {
            navController.navigate("menu_inicial") {
                popUpTo("inicio") { inclusive = true }
            }
        }
    }

    if (state.showEmailNotVerifiedDialog) {
        EmailNotVerifiedDialog(
            onDismiss = { state.onDismissEmailNotVerifiedDialog() },
            onResendEmail = { state.onResendVerificationEmailClicked() },
            isLoading = state.resendEmailLoading,
            message = state.resendEmailMessage
        )
    }

    if (state.showForgotPasswordDialog) {
        ForgotPasswordDialog(
            onDismiss = { state.onDismissForgotPasswordDialog() },
            onSendEmail = { email -> state.onForgotPasswordClicked(email) },
            isLoading = state.forgotPasswordLoading,
            message = state.forgotPasswordMessage
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "Iniciar sesión", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = state.email,
                onValueChange = { state.onEmailChanged(it.replace("\n", "")) },
                label = { Text("Correo electrónico") },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading,
                keyboardOptions = KeyboardOptions.Default.copy(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                singleLine = true
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.password,
                onValueChange = { state.onPasswordChanged(it.replace("\n", "")) },
                label = { Text("Contraseña") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading,
                keyboardOptions = KeyboardOptions.Default.copy(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                singleLine = true
            )

            state.errorMessage?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = it, color = Color.Red, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { state.onLoginClicked() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading
            ) {
                Text("Iniciar sesión")
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { navController.navigate("registro") },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading
            ) {
                Text("¿No tienes cuenta? Regístrate")
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = { loginViewModel.onShowForgotPasswordDialog() }) {
                Text("¿Olvidaste tu contraseña?")
            }
        }

        if (state.isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        }
    }
}

@Composable
fun EmailNotVerifiedDialog(
    onDismiss: () -> Unit,
    onResendEmail: () -> Unit,
    isLoading: Boolean,
    message: String?
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verificación de correo") },
        text = {
            Column {
                Text("Tu correo electrónico no ha sido verificado. Por favor, revisa tu bandeja de entrada.")
                message?.let {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(it, color = if (it.startsWith("Error")) Color.Red else MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            Button(onClick = onResendEmail, enabled = !isLoading) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text("Reenviar correo")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
fun ForgotPasswordDialog(
    onDismiss: () -> Unit,
    onSendEmail: (String) -> Unit,
    isLoading: Boolean,
    message: String?
) {
    var email by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Recuperar contraseña") },
        text = {
            Column {
                Text("Ingresa tu correo electrónico para recibir un enlace de recuperación.")
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.replace("\n", "") },
                    label = { Text("Correo electrónico") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                message?.let {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(it, color = if (it.startsWith("Error")) Color.Red else MaterialTheme.colorScheme.primary)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSendEmail(email) }, enabled = !isLoading && email.isNotBlank()) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text("Enviar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}
