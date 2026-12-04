package com.example.gazosmart

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.gazosmart.data.DatosGasolineras
import com.example.gazosmart.data.GasoSmartDatabase
import com.example.gazosmart.data.GasolineraRepository
import com.example.gazosmart.ui.screens.PantallaCatalogo
import com.example.gazosmart.ui.screens.PantallaComparador
import com.example.gazosmart.ui.screens.PantallaCalculadora
import com.example.gazosmart.ui.screens.PantallaRecomendaciones
import com.example.gazosmart.ui.screens.PantallaDetalle
import com.example.gazosmart.ui.screens.PantallaInicio
import com.example.gazosmart.ui.screens.PantallaRegistro
import com.example.gazosmart.ui.screens.PantallaSaturacion
import com.example.gazosmart.ui.screens.PantallaServicio
import com.example.gazosmart.ui.theme.GAZOSMARTTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch


class MainActivity : ComponentActivity() {
    private val repositorio by lazy {
        GasolineraRepository(
            db = GasoSmartDatabase.obtener(applicationContext),
            contexto = applicationContext
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GAZOSMARTTheme {

                PantallaPrincipal(repositorio)
            }
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Composable
fun PantallaPrincipal(repositorio: GasolineraRepository, modifier: Modifier = Modifier) {
    var pantalla by rememberSaveable { mutableStateOf("inicio") }
    var gasolineraSeleccionadaId by rememberSaveable { mutableStateOf<Int?>(null) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val estadoCatalogo = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var datos by remember { mutableStateOf<DatosGasolineras?>(null) }
    var errorCarga by remember { mutableStateOf(false) }
    var intentoCarga by remember { mutableStateOf(0) }
    var guardando by remember { mutableStateOf(false) }
    var actualizando by remember { mutableStateOf(false) }
    var mensajeActualizacion by remember { mutableStateOf<String?>(null) }
    var errorActualizacion by remember { mutableStateOf(false) }

    val volverA = when (pantalla) {
        "detalle" -> "catalogo"
        "editar", "calcular-estacion" -> "detalle"
        else -> null
    }
    val titulo = when (pantalla) {
        "catalogo" -> "Catálogo"
        "registrar" -> "Registrar gasolinera"
        "comparador" -> "Comparador de precios"
        "servicio" -> "Evaluaciones"
        "saturacion" -> "Reportes de espera"
        "calculadora", "calcular-estacion" -> "Calculadora"
        "recomendaciones" -> "Recomendaciones"
        "detalle" -> "Detalle de la gasolinera"
        "editar" -> "Editar gasolinera"
        else -> "Inicio"
    }
    BackHandler(enabled = volverA != null && drawerState.isClosed) {
        if (volverA != null) pantalla = volverA
    }

    LaunchedEffect(repositorio, intentoCarga) {
        errorCarga = false
        try {
            repositorio.completarMunicipiosGuardados()
            repositorio.observarDatos().collect { datos = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("GazoSmart", "Error al leer la base de datos", e)
            errorCarga = true
        }
    }

    fun guardar(mensaje: String, operacion: suspend () -> Unit, alGuardar: () -> Unit = {}) {
        if (guardando) return
        val pantallaOrigen = pantalla
        guardando = true
        scope.launch {
            try {
                operacion()
                if (pantalla == pantallaOrigen) alGuardar()
                Toast.makeText(context, mensaje, Toast.LENGTH_SHORT).show()
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                Toast.makeText(context, e.message ?: "Verifica los datos", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Log.e("GazoSmart", "Error al guardar los datos", e)
                Toast.makeText(context, "No se pudo guardar el cambio", Toast.LENGTH_LONG).show()
            } finally {
                guardando = false
            }
        }
    }

    fun actualizarPrecios() {
        if (actualizando) return
        actualizando = true
        mensajeActualizacion = null
        errorActualizacion = false
        scope.launch {
            try {
                val resultado = repositorio.actualizarPrecios()
                val porConfirmar = resultado.estacionesConPreciosPorConfirmar
                mensajeActualizacion = "${resultado.estaciones} estaciones actualizadas" +
                    if (porConfirmar > 0) " · $porConfirmar con precios por confirmar" else ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("GazoSmart", "Error al actualizar precios de la CNE", e)
                errorActualizacion = true
                mensajeActualizacion = if (datos?.gasolineras?.isNotEmpty() == true) {
                    "No se pudo consultar la CNE. Puedes seguir viendo los datos guardados."
                } else {
                    "No se pudo consultar la CNE. Revisa la conexión e inténtalo de nuevo."
                }
            } finally {
                actualizando = false
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = volverA == null,
        drawerContent = {
            ModalDrawerSheet {
                Text(
                    "GazoSmart",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.titleLarge
                )
                NavigationDrawerItem(
                    label = { Text("Inicio") },
                    selected = pantalla == "inicio",
                    onClick = {
                        pantalla = "inicio"
                        scope.launch { drawerState.close() }
                    }
                )

                NavigationDrawerItem(
                    label = { Text("Catálogo") },
                    selected = pantalla == "catalogo",
                    onClick = {
                        pantalla = "catalogo"
                        scope.launch { drawerState.close() }
                    }
                )

                NavigationDrawerItem(
                    label = { Text("Registrar gasolinera") },
                    selected = pantalla == "registrar",
                    onClick = {
                        pantalla = "registrar"
                        scope.launch { drawerState.close() }
                    }
                )

                NavigationDrawerItem(
                    label = { Text("Comparador de precios") },
                    selected = pantalla == "comparador",
                    onClick = {
                        pantalla = "comparador"
                        scope.launch { drawerState.close() }
                    }
                )

                NavigationDrawerItem(
                    label = { Text("Evaluaciones de servicio") },
                    selected = pantalla == "servicio",
                    onClick = {
                        pantalla = "servicio"
                        scope.launch { drawerState.close() }
                    }
                )

                NavigationDrawerItem(
                    label = { Text("Reportes de espera") },
                    selected = pantalla == "saturacion",
                    onClick = {
                        pantalla = "saturacion"
                        scope.launch { drawerState.close() }
                    }
                )

                NavigationDrawerItem(
                    label = { Text("Calculadora") },
                    selected = pantalla == "calculadora",
                    onClick = {
                        pantalla = "calculadora"
                        scope.launch { drawerState.close() }
                    }
                )

                NavigationDrawerItem(
                    label = { Text("Recomendaciones") },
                    selected = pantalla == "recomendaciones",
                    onClick = {
                        pantalla = "recomendaciones"
                        scope.launch { drawerState.close() }
                    }
                )
            }
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                BarraGazoSmart(
                    titulo = titulo,
                    puedeVolver = volverA != null,
                    onNavegar = {
                        if (volverA != null) {
                            pantalla = volverA
                        } else {
                            scope.launch { drawerState.open() }
                        }
                    }
                )
            }
        ) { innerPadding ->
            val actuales = datos
            if (errorCarga || actuales == null) {
                Column(modifier.fillMaxSize().padding(innerPadding).padding(16.dp)) {
                    if (errorCarga) {
                        Text("No se pudo abrir la base de datos")
                        Button(onClick = { intentoCarga++ }) { Text("Reintentar") }
                    } else {
                        CircularProgressIndicator()
                    }
                }
                return@Scaffold
            }

            val gasolineras = actuales.gasolineras
            val seleccionada = if (gasolineraSeleccionadaId == null) {
                null
            } else {
                gasolineras.firstOrNull { gasolinera -> gasolinera.id == gasolineraSeleccionadaId }
            }
            Column(modifier.fillMaxSize().padding(innerPadding)) {
                when (pantalla) {
                    "inicio" -> PantallaInicio(
                        listaGasolineras = gasolineras,
                        listaEvaluaciones = actuales.evaluaciones,
                        onIr = { destino -> pantalla = destino }
                    )

                    "catalogo" -> estadoCatalogo.SaveableStateProvider("catalogo") {
                        PantallaCatalogo(
                            listaGasolineras = gasolineras,
                            listaReportes = actuales.reportes,
                            listaEvaluaciones = actuales.evaluaciones,
                            actualizando = actualizando,
                            mensajeActualizacion = mensajeActualizacion,
                            errorActualizacion = errorActualizacion,
                            onActualizar = { actualizarPrecios() },
                            onRegistrar = { pantalla = "registrar" },
                            onVerDetalle = { gasolinera ->
                                gasolineraSeleccionadaId = gasolinera.id
                                pantalla = "detalle"
                            }
                        )
                    }

                    "detalle", "editar" -> {
                        if (seleccionada == null) {
                            Text("La gasolinera ya no está disponible")
                            Button(onClick = { pantalla = "catalogo" }) { Text("Volver al catálogo") }
                        } else if (pantalla == "detalle") {
                            PantallaDetalle(
                                gasolinera = seleccionada,
                                guardando = guardando,
                                onEditar = { pantalla = "editar" },
                                onCalcular = { pantalla = "calcular-estacion" },
                                onEliminar = {
                                    guardar(
                                        "Gasolinera eliminada",
                                        { repositorio.eliminarGasolinera(seleccionada.id) }
                                    ) {
                                        gasolineraSeleccionadaId = null
                                        pantalla = "catalogo"
                                    }
                                }
                            )
                        } else {
                            PantallaRegistro(guardando = guardando, gasolineraEditar = seleccionada) {
                                guardar("Gasolinera modificada", { repositorio.guardarGasolinera(it) }) {
                                    pantalla = "detalle"
                                }
                            }
                        }
                    }

                    "registrar" -> PantallaRegistro(guardando = guardando) {
                        guardar("Gasolinera registrada", { repositorio.guardarGasolinera(it) }) {
                            estadoCatalogo.removeState("catalogo")
                            pantalla = "catalogo"
                        }
                    }

                    "comparador" -> PantallaComparador(listaGasolineras = gasolineras)

                    "servicio" -> PantallaServicio(
                        listaGasolineras = gasolineras,
                        listaEvaluaciones = actuales.evaluaciones,
                        guardando = guardando
                    ) { evaluacion, alGuardar ->
                        guardar("Evaluación registrada", { repositorio.guardarEvaluacion(evaluacion) }, alGuardar)
                    }

                    "saturacion" -> PantallaSaturacion(
                        listaGasolineras = gasolineras,
                        listaReportes = actuales.reportes,
                        guardando = guardando
                    ) { reporte, alGuardar ->
                        guardar("Reporte registrado", { repositorio.guardarReporte(reporte) }, alGuardar)
                    }

                    "calculadora" -> PantallaCalculadora(listaGasolineras = gasolineras)
                    "calcular-estacion" -> PantallaCalculadora(
                        listaGasolineras = gasolineras,
                        gasolineraInicial = seleccionada
                    )

                    "recomendaciones" -> PantallaRecomendaciones(
                        listaGasolineras = gasolineras,
                        listaEvaluaciones = actuales.evaluaciones,
                        listaReportes = actuales.reportes
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BarraGazoSmart(
    titulo: String,
    puedeVolver: Boolean,
    onNavegar: () -> Unit
) {
    TopAppBar(
        title = { Text(titulo) },
        navigationIcon = {
            IconButton(onClick = onNavegar) {
                if (puedeVolver) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                } else {
                    Icon(Icons.Default.Menu, contentDescription = "Abrir menú")
                }
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    GAZOSMARTTheme {
        Greeting("Android")
    }
}
