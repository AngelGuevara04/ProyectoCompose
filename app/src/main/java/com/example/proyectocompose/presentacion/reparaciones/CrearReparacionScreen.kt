package com.example.proyectocompose.presentacion.reparaciones

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrearReparacionScreen(
    navController: NavController,
    viewModel: CrearReparacionViewModel = viewModel(factory = CrearReparacionViewModel.Factory)
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(contract = ActivityResultContracts.TakePicturePreview()) { bitmap ->
        viewModel.onImageAdded(bitmap)
    }

    LaunchedEffect(viewModel.postSuccess) {
        if (viewModel.postSuccess) {
            navController.popBackStack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nueva Solicitud de Reparación") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedTextField(
                value = viewModel.titulo,
                onValueChange = { viewModel.onTituloChanged(it) },
                label = { Text("Título de la publicación") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                supportingText = { Text("${viewModel.titulo.length} / 100") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = viewModel.descripcion,
                onValueChange = { viewModel.onDescripcionChanged(it) },
                label = { Text("Describe el problema") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
                maxLines = 6,
                supportingText = { Text("${viewModel.descripcion.length} / 1000") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = viewModel.categoria,
                onValueChange = { viewModel.onCategoriaChanged(it) },
                label = { Text("Categoría (ej. Electrodoméstico)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                supportingText = { Text("${viewModel.categoria.length} / 50") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = viewModel.queEs,
                onValueChange = { viewModel.onQueEsChanged(it) },
                label = { Text("¿Qué es? (ej. Lavadora)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                supportingText = { Text("${viewModel.queEs.length} / 50") }
            )
            Spacer(modifier = Modifier.height(16.dp))
            
            Button(onClick = { launcher.launch(null) }) {
                Icon(Icons.Default.AddAPhoto, contentDescription = "Añadir foto")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Añadir Foto del Problema")
            }

            if (viewModel.imagenes.isNotEmpty()) {
                LazyRow(modifier = Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(viewModel.imagenes) { index, imageString ->
                        val imageBitmap = remember(imageString) {
                            try {
                                val bytes = Base64.decode(imageString, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size).asImageBitmap()
                            } catch (e: Exception) { null }
                        }
                        imageBitmap?.let {
                            Box {
                                Image(bitmap = it, contentDescription = null, modifier = Modifier.size(100.dp))
                                IconButton(onClick = { viewModel.onImageRemoved(index) }, modifier = Modifier.align(Alignment.TopEnd)) {
                                    Icon(Icons.Default.Close, contentDescription = "Eliminar imagen", tint = Color.White)
                                }
                            }
                        }
                    }
                }
            }
            
            viewModel.errorMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.height(8.dp))
            }

            Button(
                onClick = { viewModel.onPublicarClicked() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !viewModel.isLoading
            ) {
                if (viewModel.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                } else {
                    Text("Publicar Solicitud")
                }
            }
        }
    }
}
