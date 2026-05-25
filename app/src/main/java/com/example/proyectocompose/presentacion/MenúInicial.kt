package com.example.proyectocompose.presentacion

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
