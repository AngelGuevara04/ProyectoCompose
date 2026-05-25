package com.example.proyectocompose.presentacion.bitacora

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.proyectocompose.persistencia.model.EntradaBitacora
import com.example.proyectocompose.persistencia.model.EstadoReparacion
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaBitacora(viewModel: BitacoraViewModel = viewModel(factory = BitacoraViewModel.Factory)) {
    val reparacion = viewModel.reparacion
    val dateFormatter = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val shortDateFormatter = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    var mostrarFormularioAvance by remember { mutableStateOf(false) }

    val datePickerState = rememberDatePickerState()

    if (viewModel.showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { viewModel.showDatePicker = false },
            confirmButton = {
                TextButton(onClick = { viewModel.onFechaEstimadaSelected(datePickerState.selectedDateMillis) }) {
                    Text("Aceptar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (reparacion == null || viewModel.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
        val esTecnicoAsignado = viewModel.userId == reparacion.tecnicoAsignadoId
        val esDueño = viewModel.userId == reparacion.userId
        val estadoEntregado = reparacion.estado == EstadoReparacion.ENTREGADO.name

        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Seguimiento de Reparación", style = MaterialTheme.typography.headlineSmall)
            }
            
            reparacion.fechaEstimadaEntrega?.let {
                Text(
                    text = "Fecha estimada de entrega: ${shortDateFormatter.format(it)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            
            Spacer(modifier = Modifier.height(16.dp))

            // SOLO EL CLIENTE puede dejar reseña cuando el estado es ENTREGADO
            if (esDueño && estadoEntregado && reparacion.reseña == null) {
                FormularioReseña(viewModel)
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Vista de la reseña (visible para ambos)
            reparacion.reseña?.let { reseña ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Calificación del Cliente", fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.padding(vertical = 4.dp)) {
                            repeat(5) { index ->
                                Icon(
                                    imageVector = if (index < reseña.calificacion) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = null,
                                    tint = Color(0xFFFFB300)
                                )
                            }
                        }
                        Text(text = "\"${reseña.comentario}\"", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // SOLO EL TÉCNICO ASIGNADO puede añadir avances
            if (esTecnicoAsignado && reparacion.estado != EstadoReparacion.CERRADO.name) {
                Button(
                    onClick = { mostrarFormularioAvance = !mostrarFormularioAvance },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (mostrarFormularioAvance) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(if (mostrarFormularioAvance) Icons.Default.Close else Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (mostrarFormularioAvance) "Cancelar Entrada" else "Añadir Avance Técnico")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            AnimatedVisibility(visible = mostrarFormularioAvance) {
                Card(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        NuevaEntradaForm(viewModel, shortDateFormatter) { mostrarFormularioAvance = false }
                    }
                }
            }

            // Historial (Visible para ambos)
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(reparacion.bitacora.sortedByDescending { it.timestamp }) { entrada ->
                    EntradaBitacoraItem(entrada, dateFormatter)
                }
            }
        }
    }
}

@Composable
fun FormularioReseña(viewModel: BitacoraViewModel) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("¡Tu equipo ha sido entregado!", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text("Por favor, califica el trabajo del técnico:", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(12.dp))
            Row {
                repeat(5) { index ->
                    val starIndex = index + 1
                    Icon(
                        imageVector = if (starIndex <= viewModel.calificacionReseña) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp).clickable { viewModel.calificacionReseña = starIndex },
                        tint = if (starIndex <= viewModel.calificacionReseña) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(value = viewModel.comentarioReseña, onValueChange = { viewModel.comentarioReseña = it }, label = { Text("Escribe una breve reseña") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = { viewModel.enviarReseña() }, enabled = !viewModel.isLoading, modifier = Modifier.fillMaxWidth()) {
                Text("Enviar Calificación y Cerrar Reparación")
            }
            if (viewModel.errorMessage != null) {
                Text(viewModel.errorMessage!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun EntradaBitacoraItem(entrada: EntradaBitacora, dateFormatter: SimpleDateFormat) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(16.dp)) {
            Box(modifier = Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.primary))
            Box(modifier = Modifier.width(2.dp).weight(1f).background(MaterialTheme.colorScheme.outlineVariant))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Card(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = entrada.etapa, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    entrada.timestamp?.let { Text(text = dateFormatter.format(it), style = MaterialTheme.typography.bodySmall) }
                }
                Text(text = entrada.notas, style = MaterialTheme.typography.bodyMedium)
                if (entrada.imagenes.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(entrada.imagenes) { img ->
                            val bitmap = remember(img) {
                                val bytes = Base64.decode(img, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size).asImageBitmap()
                            }
                            Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(80.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NuevaEntradaForm(viewModel: BitacoraViewModel, dateFormatter: SimpleDateFormat, onSaved: () -> Unit) {
    var etapaExpanded by remember { mutableStateOf(false) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { viewModel.onImageAdded(it) }

    Column {
        ExposedDropdownMenuBox(expanded = etapaExpanded, onExpandedChange = { etapaExpanded = !etapaExpanded }) {
            OutlinedTextField(
                value = viewModel.nuevaEntradaEtapa,
                onValueChange = {},
                readOnly = true,
                label = { Text("Etapa Actual") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = etapaExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = etapaExpanded, onDismissRequest = { etapaExpanded = false }) {
                viewModel.etapasDisponibles.forEach { etapa ->
                    DropdownMenuItem(text = { Text(etapa) }, onClick = {
                        viewModel.onNuevaEntradaEtapaChanged(etapa)
                        etapaExpanded = false
                    })
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = viewModel.fechaEstimadaSeleccionada?.let { dateFormatter.format(it) } ?: "",
                onValueChange = {},
                label = { Text("Fecha estimada de entrega") },
                modifier = Modifier.fillMaxWidth(),
                readOnly = true,
                enabled = false
            )
            Box(modifier = Modifier.matchParentSize().clickable { viewModel.showDatePicker = true })
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = viewModel.nuevaEntradaNotas, onValueChange = { viewModel.onNuevaEntradaNotasChanged(it) }, label = { Text("Descripción del avance") }, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        Button(onClick = { camera.launch(null) }) { Icon(Icons.Default.PhotoCamera, null); Text(" Tomar Evidencia") }
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = { viewModel.onGuardarNuevaEntradaClicked(); if(viewModel.errorMessage == null) onSaved() }, modifier = Modifier.fillMaxWidth()) {
            Text("Publicar Avance")
        }
    }
}
