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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.gazosmart.data.DatosGasolineras
import com.example.gazosmart.data.GasoSmartDatabase
import com.example.gazosmart.data.GasolineraRepository
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.ui.screens.DialogoBusquedaRapida
import com.example.gazosmart.ui.screens.PantallaCalculadora
import com.example.gazosmart.ui.screens.PantallaCatalogo
import com.example.gazosmart.ui.screens.PantallaComparador
import com.example.gazosmart.ui.screens.PantallaConfiguracion
import com.example.gazosmart.ui.screens.PantallaDetalle
import com.example.gazosmart.ui.screens.PantallaInicio
import com.example.gazosmart.ui.screens.PantallaRecomendaciones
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
    var pantallaAnteriorDetalle by rememberSaveable { mutableStateOf("catalogo") }
    var gasolineraSeleccionadaId by rememberSaveable { mutableStateOf<Int?>(null) }
    var mostrarBusquedaRapida by rememberSaveable { mutableStateOf(false) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val estadoCatalogo = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val narrador = rememberNarradorVoz()

    var datos by remember { mutableStateOf<DatosGasolineras?>(null) }
    var ubicacionUsuario by remember { mutableStateOf<CoordenadaUsuario?>(null) }
    var errorCarga by remember { mutableStateOf(false) }
    var intentoCarga by remember { mutableStateOf(0) }
    var guardando by remember { mutableStateOf(false) }
    var actualizando by remember { mutableStateOf(false) }
    var mensajeActualizacion by remember { mutableStateOf<String?>(null) }
    var errorActualizacion by remember { mutableStateOf(false) }

    val sacudidaEnSegundoPlano by ServicioSacudida.activo.collectAsState()
    DetectorSacudidaActivo(habilitado = datos != null && !mostrarBusquedaRapida && !sacudidaEnSegundoPlano) {
        mostrarBusquedaRapida = true
    }

    val volverA = when (pantalla) {
        "detalle" -> pantallaAnteriorDetalle
        "editar", "calcular-estacion" -> "detalle"
        else -> null
    }
    val titulo = when (pantalla) {
        "catalogo" -> "Catálogo"
        "registrar" -> "Registrar gasolinera manual"
        "comparador" -> "Comparador de precios"
        "servicio" -> "Evaluaciones"
        "saturacion" -> "Reportes de espera"
        "calculadora", "calcular-estacion" -> "Calculadora"
        "recomendaciones" -> "Recomendaciones"
        "configuracion" -> "Vehículos y preferencias"
        "detalle" -> "Detalle de la gasolinera"
        "editar" -> "Editar gasolinera manual"
        else -> "GazoSmart"
    }

    BackHandler(enabled = volverA != null && drawerState.isClosed) {
        if (volverA != null) pantalla = volverA
    }

    LaunchedEffect(Unit) {
        if (tienePermisoUbicacion(context)) {
            obtenerUbicacionActual(context)?.let { ubicacionUsuario = it }
        }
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

    fun guardar(
        mensaje: String?,
        operacion: suspend () -> Unit,
        alGuardar: () -> Unit = {}
    ) {
        if (guardando) return
        val pantallaOrigen = pantalla
        guardando = true
        scope.launch {
            try {
                operacion()
                if (pantalla == pantallaOrigen) alGuardar()
                if (!mensaje.isNullOrBlank()) {
                    Toast.makeText(context, mensaje, Toast.LENGTH_SHORT).show()
                }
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
                    "No se pudo consultar la CNE. Puedes seguir viendo los datos guardados sin conexión."
                } else {
                    "No se pudo consultar la CNE. Revisa la conexión e inténtalo de nuevo."
                }
            } finally {
                actualizando = false
            }
        }
    }

    fun platicarEstacionAlConductor(actuales: DatosGasolineras, gasolinera: Gasolinera) {
        val reportesRecientes = ultimosReportes(actuales.reportes)
        val dist = distanciaEstacionKm(
            gasolinera,
            ubicacionUsuario?.latitud,
            ubicacionUsuario?.longitud
        )
        val guion = armarPlaticaGasolinera(
            gasolinera = gasolinera,
            combustiblePreferido = actuales.preferencias.combustibleHabitual,
            distanciaKm = dist,
            vehiculoActivo = actuales.vehiculoActivo,
            evaluaciones = actuales.evaluaciones,
            reporteReciente = reportesRecientes[gasolinera.id]
        )
        narrador.alternarPlaticaEstacion(guion, gasolinera.id)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = volverA == null,
        drawerContent = {
            ModalDrawerSheet {
                Text(
                    "GazoSmart",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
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
                    label = { Text("Vehículos y preferencias") },
                    selected = pantalla == "configuracion",
                    onClick = {
                        pantalla = "configuracion"
                        scope.launch { drawerState.close() }
                    }
                )
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                NavigationDrawerItem(
                    label = { Text("Catálogo (API CNE y manuales)") },
                    selected = pantalla == "catalogo",
                    onClick = {
                        pantalla = "catalogo"
                        scope.launch { drawerState.close() }
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Registrar gasolinera manual") },
                    selected = pantalla == "registrar",
                    onClick = {
                        pantalla = "registrar"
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
                NavigationDrawerItem(
                    label = { Text("Comparador de precios") },
                    selected = pantalla == "comparador",
                    onClick = {
                        pantalla = "comparador"
                        scope.launch { drawerState.close() }
                    }
                )
                NavigationDrawerItem(
                    label = { Text("Calculadora de carga y traslado") },
                    selected = pantalla == "calculadora",
                    onClick = {
                        pantalla = "calculadora"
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
            }
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                BarraGazoSmart(
                    titulo = titulo,
                    puedeVolver = volverA != null,
                    hablando = narrador.hablando,
                    onDetenerVoz = { narrador.detener() },
                    onBusquedaRapida = { mostrarBusquedaRapida = true },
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

            if (mostrarBusquedaRapida) {
                DialogoBusquedaRapida(
                    gasolineras = actuales.gasolineras,
                    preferencias = actuales.preferencias,
                    vehiculoActivo = actuales.vehiculoActivo,
                    ubicacionActual = ubicacionUsuario,
                    narrador = narrador,
                    onUbicacionObtenida = { ubicacionUsuario = it },
                    onCerrar = { mostrarBusquedaRapida = false }
                )
            }

            val gasolineras = actuales.gasolineras
            val preferencias = actuales.preferencias
            val vehiculoActivo = actuales.vehiculoActivo
            val seleccionada = gasolineraSeleccionadaId?.let { idBuscado ->
                gasolineras.firstOrNull { it.id == idBuscado }
            }

            fun abrirDetalleDesde(origen: String, gasolinera: Gasolinera) {
                pantallaAnteriorDetalle = origen
                gasolineraSeleccionadaId = gasolinera.id
                pantalla = "detalle"
            }

            Column(modifier.fillMaxSize().padding(innerPadding)) {
                when (pantalla) {
                    "inicio" -> PantallaInicio(
                        listaGasolineras = gasolineras,
                        listaEvaluaciones = actuales.evaluaciones,
                        preferencias = preferencias,
                        vehiculoActivo = vehiculoActivo,
                        onAbrirBusquedaRapida = { mostrarBusquedaRapida = true },
                        onIr = { destino -> pantalla = destino }
                    )

                    "configuracion" -> PantallaConfiguracion(
                        preferencias = preferencias,
                        vehiculos = actuales.vehiculos,
                        guardando = guardando,
                        onGuardarPreferencias = { nuevas ->
                            guardar(null, { repositorio.guardarPreferencias(nuevas) })
                        },
                        onGuardarVehiculo = { vehiculo, alTerminar ->
                            val msg = if (vehiculo.id == 0) "Vehículo registrado" else "Vehículo actualizado"
                            guardar(msg, { repositorio.guardarVehiculo(vehiculo) }, alTerminar)
                        },
                        onActivarVehiculo = { vehiculo ->
                            guardar(
                                "${vehiculo.nombre} ahora es tu vehículo activo",
                                { repositorio.activarVehiculo(vehiculo.id) }
                            )
                        },
                        onEliminarVehiculo = { vehiculo ->
                            guardar("Vehículo eliminado", { repositorio.eliminarVehiculo(vehiculo.id) })
                        },
                        onProbarVoz = {
                            val textoVehiculo = vehiculoActivo?.let {
                                "Tu vehículo activo es ${it.nombre}, con rendimiento de ${it.rendimientoKmPorLitro} kilómetros por litro."
                            } ?: "Aún no has seleccionado un vehículo activo."
                            narrador.hablar(
                                "Hola, soy tu copiloto GazoSmart. Tu combustible habitual es ${preferencias.combustibleHabitual} " +
                                    "y tu prioridad favorita es ${preferencias.prioridadBusqueda}. $textoVehiculo"
                            )
                        }
                    )

                    "catalogo" -> estadoCatalogo.SaveableStateProvider("catalogo") {
                        PantallaCatalogo(
                            listaGasolineras = gasolineras,
                            listaReportes = actuales.reportes,
                            listaEvaluaciones = actuales.evaluaciones,
                            actualizando = actualizando,
                            mensajeActualizacion = mensajeActualizacion,
                            errorActualizacion = errorActualizacion,
                            combustibleHabitual = preferencias.combustibleHabitual,
                            ubicacionUsuario = ubicacionUsuario,
                            estacionHablandoId = if (narrador.hablando) narrador.estacionHablandoId else null,
                            onPlaticar = { platicarEstacionAlConductor(actuales, it) },
                            onActualizar = { actualizarPrecios() },
                            onRegistrar = { pantalla = "registrar" },
                            onVerDetalle = { abrirDetalleDesde("catalogo", it) }
                        )
                    }

                    "detalle", "editar" -> {
                        if (seleccionada == null) {
                            Column(Modifier.padding(16.dp)) {
                                Text("La gasolinera ya no está disponible")
                                Button(onClick = { pantalla = "catalogo" }) { Text("Volver al catálogo") }
                            }
                        } else if (pantalla == "detalle") {
                            PantallaDetalle(
                                gasolinera = seleccionada,
                                guardando = guardando,
                                combustibleHabitual = preferencias.combustibleHabitual,
                                vehiculoActivo = vehiculoActivo,
                                ubicacionUsuario = ubicacionUsuario,
                                hablandoEstaEstacion = narrador.hablando && narrador.estacionHablandoId == seleccionada.id,
                                onPlaticar = { platicarEstacionAlConductor(actuales, seleccionada) },
                                onEditar = {
                                    if (!seleccionada.esDeApi) {
                                        pantalla = "editar"
                                    }
                                },
                                onCalcular = { pantalla = "calcular-estacion" },
                                onEliminar = {
                                    guardar(
                                        "Gasolinera eliminada",
                                        { repositorio.eliminarGasolinera(seleccionada.id) }
                                    ) {
                                        gasolineraSeleccionadaId = null
                                        pantalla = pantallaAnteriorDetalle
                                    }
                                }
                            )
                        } else {
                            PantallaRegistro(
                                guardando = guardando,
                                gasolineraEditar = seleccionada,
                                ubicacionActual = ubicacionUsuario,
                                onUbicacionObtenida = { ubicacionUsuario = it }
                            ) { editada ->
                                guardar("Gasolinera modificada", { repositorio.guardarGasolinera(editada) }) {
                                    pantalla = "detalle"
                                }
                            }
                        }
                    }

                    "registrar" -> PantallaRegistro(
                        guardando = guardando,
                        ubicacionActual = ubicacionUsuario,
                        onUbicacionObtenida = { ubicacionUsuario = it }
                    ) { nueva ->
                        guardar("Gasolinera manual registrada", { repositorio.guardarGasolinera(nueva) }) {
                            estadoCatalogo.removeState("catalogo")
                            pantalla = "catalogo"
                        }
                    }

                    "comparador" -> PantallaComparador(
                        listaGasolineras = gasolineras,
                        combustibleHabitual = preferencias.combustibleHabitual,
                        onVerDetalle = { abrirDetalleDesde("comparador", it) }
                    )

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

                    "calculadora" -> PantallaCalculadora(
                        listaGasolineras = gasolineras,
                        combustibleHabitual = preferencias.combustibleHabitual,
                        vehiculoActivo = vehiculoActivo,
                        ubicacionUsuario = ubicacionUsuario
                    )

                    "calcular-estacion" -> PantallaCalculadora(
                        listaGasolineras = gasolineras,
                        gasolineraInicial = seleccionada,
                        combustibleHabitual = preferencias.combustibleHabitual,
                        vehiculoActivo = vehiculoActivo,
                        ubicacionUsuario = ubicacionUsuario
                    )

                    "recomendaciones" -> PantallaRecomendaciones(
                        listaGasolineras = gasolineras,
                        listaEvaluaciones = actuales.evaluaciones,
                        listaReportes = actuales.reportes,
                        preferencias = preferencias,
                        vehiculoActivo = vehiculoActivo,
                        ubicacionUsuario = ubicacionUsuario,
                        estacionHablandoId = if (narrador.hablando) narrador.estacionHablandoId else null,
                        onUbicacionActualizada = { ubicacionUsuario = it },
                        onPlaticarEstacion = { platicarEstacionAlConductor(actuales, it) },
                        onVerDetalle = { abrirDetalleDesde("recomendaciones", it) }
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
    hablando: Boolean,
    onDetenerVoz: () -> Unit,
    onBusquedaRapida: () -> Unit,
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
        },
        actions = {
            if (hablando) {
                IconButton(onClick = onDetenerVoz) {
                    Icon(
                        Icons.Default.Stop,
                        contentDescription = "Detener voz",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            IconButton(onClick = onBusquedaRapida) {
                Icon(
                    Icons.Default.Vibration,
                    contentDescription = "Búsqueda rápida"
                )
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
