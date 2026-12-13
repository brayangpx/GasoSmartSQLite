package com.example.gazosmart

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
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
import com.example.gazosmart.ui.screens.PantallaDestinos
import com.example.gazosmart.ui.screens.PantallaInicio
import com.example.gazosmart.ui.screens.PantallaMisVisitas
import com.example.gazosmart.ui.screens.PantallaRecomendaciones
import com.example.gazosmart.ui.screens.PantallaRegistro
import com.example.gazosmart.ui.screens.PantallaSaturacion
import com.example.gazosmart.ui.screens.PantallaServicio
import com.example.gazosmart.ui.theme.GAZOSMARTTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var accesoRapido by mutableStateOf<String?>(null)
    private val repositorio by lazy {
        GasolineraRepository(
            db = GasoSmartDatabase.obtener(applicationContext),
            contexto = applicationContext
        )
    }
    private val viewModel by viewModels<GazoSmartViewModel> {
        viewModelFactory { initializer { GazoSmartViewModel(repositorio) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) accesoRapido = intent.getStringExtra(ACCESO_RAPIDO)
        enableEdgeToEdge()
        setContent {
            GAZOSMARTTheme {
                PantallaPrincipal(viewModel, accesoRapido = accesoRapido, onAtenderAcceso = { accesoRapido = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        accesoRapido = intent.getStringExtra(ACCESO_RAPIDO)
    }

    override fun onResume() {
        super.onResume()
        ServicioCronometroMaps.minimizarSiVisible(this)
    }

    companion object {
        internal const val ACCESO_RAPIDO = "acceso_busqueda_rapida"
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
internal fun PantallaPrincipal(
    viewModel: GazoSmartViewModel,
    modifier: Modifier = Modifier,
    accesoRapido: String? = null,
    onAtenderAcceso: () -> Unit = {}
) {
    var pantalla by rememberSaveable { mutableStateOf("inicio") }
    var pantallaAnteriorDetalle by rememberSaveable { mutableStateOf("catalogo") }
    var gasolineraSeleccionadaId by rememberSaveable { mutableStateOf<Int?>(null) }
    var mostrarBusquedaRapida by rememberSaveable { mutableStateOf(false) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val estadoCatalogo = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val narrador = rememberNarradorVoz()
    val snackbarHost = remember { SnackbarHostState() }

    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val datos = estado.datos
    var ubicacionUsuario by remember { mutableStateOf<CoordenadaUsuario?>(null) }

    LaunchedEffect(accesoRapido, datos != null) {
        if (accesoRapido == null || datos == null) return@LaunchedEffect
        onAtenderAcceso()
        when (accesoRapido) {
            "catalogo" -> {
                pantalla = "catalogo"
                if (datos.gasolineras.isEmpty()) viewModel.actualizarPrecios()
            }
            "configurar-vehiculo" -> pantalla = "configurar-vehiculo"
        }
        mostrarBusquedaRapida = false
        if (drawerState.isOpen) drawerState.close()
    }

    val sacudidaEnSegundoPlano by ServicioSacudida.activo.collectAsStateWithLifecycle()
    DetectorSacudidaActivo(habilitado = datos != null && !mostrarBusquedaRapida && !sacudidaEnSegundoPlano) {
        mostrarBusquedaRapida = true
    }

    val volverA = when (pantalla) {
        "destinos", "visitas", "configurar-vehiculo" -> "inicio"
        "detalle" -> pantallaAnteriorDetalle
        "editar", "calcular-estacion", "evaluar-estacion", "reportar-estacion" -> "detalle"
        else -> null
    }
    val titulo = when (pantalla) {
        "catalogo" -> "Gasolineras"
        "registrar" -> "Registrar gasolinera manual"
        "comparador" -> "Comparador de precios"
        "servicio", "evaluar-estacion" -> "Evaluaciones"
        "saturacion", "reportar-estacion" -> "Reportes de espera"
        "calculadora", "calcular-estacion" -> "Calculadora"
        "recomendaciones" -> "Recomendaciones"
        "configuracion", "configurar-vehiculo" -> "Perfiles y vehículos"
        "destinos" -> "Destino del viaje"
        "visitas" -> "Mis visitas"
        "detalle" -> "Detalle de la gasolinera"
        "editar" -> "Editar gasolinera manual"
        else -> "GazoSmart"
    }

    val menuVisible = drawerState.isOpen || drawerState.targetValue == DrawerValue.Open
    BackHandler(enabled = volverA != null && !menuVisible) {
        if (volverA != null) pantalla = volverA
    }
    BackHandler(enabled = menuVisible) {
        scope.launch { drawerState.close() }
    }

    LaunchedEffect(Unit) {
        if (tienePermisoUbicacion(context)) {
            obtenerUbicacionActual(context)?.let { ubicacionUsuario = it }
        }
    }

    fun mostrarResultadoGuardado(resultado: ResultadoGuardado) {
        viewModel.atenderResultado(resultado)
        scope.launch { snackbarHost.showSnackbar(resultado.mensaje) }
    }

    val resultadoGuardado = estado.resultadoGuardado
    val accionFormulario = when (pantalla) {
        "configuracion", "configurar-vehiculo" -> when (resultadoGuardado?.accion) {
            AccionGuardada.PERFIL_GUARDADO -> AccionGuardada.PERFIL_GUARDADO
            else -> AccionGuardada.VEHICULO_GUARDADO
        }
        "servicio", "evaluar-estacion" -> AccionGuardada.EVALUACION_REGISTRADA
        "destinos" -> if (resultadoGuardado?.accion == AccionGuardada.DESTINO_SELECCIONADO) {
            AccionGuardada.DESTINO_SELECCIONADO
        } else {
            AccionGuardada.DESTINO_GUARDADO
        }
        "saturacion", "reportar-estacion" -> AccionGuardada.REPORTE_REGISTRADO
        else -> null
    }
    val guardadoEnFormulario = accionFormulario != null && resultadoGuardado?.accion == accionFormulario

    fun atenderGuardadoEnFormulario() {
        resultadoGuardado?.let(::mostrarResultadoGuardado)
    }

    LaunchedEffect(resultadoGuardado, pantalla, guardadoEnFormulario, estado.errorCarga) {
        val resultado = resultadoGuardado ?: return@LaunchedEffect
        if (guardadoEnFormulario && datos != null && !estado.errorCarga) return@LaunchedEffect

        when (resultado.accion) {
            AccionGuardada.GASOLINERA_REGISTRADA -> {
                if (pantalla == "registrar") {
                    estadoCatalogo.removeState("catalogo")
                    pantalla = "catalogo"
                }
            }
            AccionGuardada.GASOLINERA_EDITADA -> {
                if (pantalla == "editar" && gasolineraSeleccionadaId == resultado.gasolineraId) {
                    pantalla = "detalle"
                }
            }
            AccionGuardada.GASOLINERA_ELIMINADA -> {
                if (pantalla == "detalle" && gasolineraSeleccionadaId == resultado.gasolineraId) {
                    gasolineraSeleccionadaId = null
                    pantalla = pantallaAnteriorDetalle
                }
            }
            else -> Unit
        }
        mostrarResultadoGuardado(resultado)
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
            combustiblePreferido = actuales.combustibleActual,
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
                Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
                    Text(
                        "GazoSmart",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        style = MaterialTheme.typography.titleLarge
                    )
                    val opciones = listOf(
                        "inicio" to "Inicio",
                        "catalogo" to "Gasolineras",
                        "recomendaciones" to "Recomendaciones",
                        "comparador" to "Comparar precios",
                        "calculadora" to "Calculadora",
                        "visitas" to "Mis visitas",
                        "configuracion" to "Perfiles y vehículos",
                        "registrar" to "Registrar gasolinera",
                        "servicio" to "Evaluaciones",
                        "saturacion" to "Reportes de espera"
                    )
                    for ((destino, etiqueta) in opciones) {
                        NavigationDrawerItem(
                            label = { Text(etiqueta) },
                            selected = pantalla == destino,
                            onClick = {
                                pantalla = destino
                                scope.launch { drawerState.close() }
                            }
                        )
                    }
                }
            }
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHost, Modifier.imePadding()) },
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
            if (estado.errorCarga || actuales == null) {
                Column(modifier.fillMaxSize().padding(innerPadding).padding(16.dp)) {
                    if (estado.errorCarga) {
                        Text("No se pudo abrir la base de datos")
                        Button(onClick = viewModel::cargarDatos) { Text("Reintentar") }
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
                    combustible = actuales.combustibleActual,
                    vehiculoActivo = actuales.vehiculoActivo,
                    destinoActivo = actuales.destinoActivo,
                    ubicacionActual = ubicacionUsuario,
                    narrador = narrador,
                    onUbicacionObtenida = { ubicacionUsuario = it },
                    onCerrar = { mostrarBusquedaRapida = false },
                    onAbrirCatalogo = {
                        mostrarBusquedaRapida = false
                        pantalla = "catalogo"
                        viewModel.actualizarPrecios()
                    },
                    onConfigurarVehiculo = {
                        mostrarBusquedaRapida = false
                        pantalla = "configurar-vehiculo"
                    }
                )
            }

            val gasolineras = actuales.gasolineras
            val preferencias = actuales.preferencias
            val combustibleActual = actuales.combustibleActual
            val vehiculoActivo = actuales.vehiculoActivo
            val usuarioActivo = actuales.usuarioActivo
            val visitaActiva = actuales.visitaActiva
            val visitasTerminadas = remember(actuales.visitas) { actuales.visitas.filter { it.salidaEn != null } }
            val resumenesVisitas = remember(visitasTerminadas) { resumirVisitasPorEstacion(visitasTerminadas) }
            val estacionDeVisita = visitaActiva?.let { visita ->
                gasolineras.firstOrNull { it.id == visita.gasolineraID }
            }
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
                        combustibleActual = combustibleActual,
                        vehiculoActivo = vehiculoActivo,
                        aliasPerfil = usuarioActivo.alias,
                        destinoActivo = actuales.destinoActivo,
                        onQuitarDestino = { viewModel.elegirDestino(usuarioActivo.id, null) },
                        guardando = estado.guardando,
                        estacionDeVisita = estacionDeVisita,
                        ultimaVisita = visitasTerminadas.firstOrNull(),
                        onVerVisita = { abrirDetalleDesde("inicio", it) },
                        onAbrirBusquedaRapida = { mostrarBusquedaRapida = true },
                        actualizandoPrecios = estado.actualizandoPrecios,
                        mensajeActualizacion = estado.mensajeActualizacion.takeIf { estado.errorActualizacion },
                        onDescargarPrecios = viewModel::actualizarPrecios,
                        onIr = { destino -> pantalla = destino }
                    )

                    "visitas" -> PantallaMisVisitas(
                        visitasTerminadas = visitasTerminadas,
                        gasolineras = gasolineras,
                        onVerEstacion = { abrirDetalleDesde("visitas", it) }
                    )

                    "destinos" -> PantallaDestinos(
                        usuarioID = usuarioActivo.id,
                        destinos = actuales.destinos,
                        ubicacionActual = ubicacionUsuario?.let { PuntoRuta(it.latitud, it.longitud) },
                        guardando = estado.guardando,
                        destinoGuardado = guardadoEnFormulario,
                        onAtenderGuardado = {
                            atenderGuardadoEnFormulario()
                            if (resultadoGuardado?.accion == AccionGuardada.DESTINO_SELECCIONADO) pantalla = "inicio"
                        },
                        onGuardar = viewModel::guardarDestino,
                        onElegir = { viewModel.elegirDestino(usuarioActivo.id, it) },
                        onEliminar = viewModel::eliminarDestino
                    )

                    "configuracion", "configurar-vehiculo" -> PantallaConfiguracion(
                        usuarios = actuales.usuarios,
                        usuarioActivo = usuarioActivo,
                        preferencias = preferencias,
                        vehiculos = actuales.vehiculos,
                        guardando = estado.guardando,
                        vehiculoGuardado = resultadoGuardado?.accion == AccionGuardada.VEHICULO_GUARDADO,
                        perfilGuardado = resultadoGuardado?.accion == AccionGuardada.PERFIL_GUARDADO,
                        abrirFormularioVehiculo = pantalla == "configurar-vehiculo",
                        onAtenderGuardado = {
                            atenderGuardadoEnFormulario()
                            if (pantalla == "configurar-vehiculo") pantalla = "inicio"
                        },
                        onGuardarPerfil = viewModel::guardarPerfil,
                        onCambiarPerfil = viewModel::cambiarPerfil,
                        onGuardarPreferencias = viewModel::guardarPreferencias,
                        onGuardarVehiculo = viewModel::guardarVehiculo,
                        onActivarVehiculo = viewModel::activarVehiculo,
                        onEliminarVehiculo = viewModel::eliminarVehiculo,
                        onProbarVoz = {
                            val textoVehiculo = vehiculoActivo?.let {
                                "Tu vehículo activo es ${it.nombre}, con rendimiento de ${it.rendimientoKmPorLitro} kilómetros por litro."
                            } ?: "Aún no has seleccionado un vehículo activo."
                            narrador.hablar(
                                "Hola, soy tu copiloto GazoSmart. Buscaremos combustible $combustibleActual. $textoVehiculo"
                            )
                        }
                    )

                    "catalogo" -> estadoCatalogo.SaveableStateProvider("catalogo") {
                        PantallaCatalogo(
                            listaGasolineras = gasolineras,
                            listaReportes = actuales.reportes,
                            listaEvaluaciones = actuales.evaluaciones,
                            actualizando = estado.actualizandoPrecios,
                            mensajeActualizacion = estado.mensajeActualizacion,
                            errorActualizacion = estado.errorActualizacion,
                            combustibleHabitual = combustibleActual,
                            ubicacionUsuario = ubicacionUsuario,
                            estacionHablandoId = if (narrador.hablando) narrador.estacionHablandoId else null,
                            onPlaticar = { platicarEstacionAlConductor(actuales, it) },
                            onActualizar = viewModel::actualizarPrecios,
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
                                usuarioID = usuarioActivo.id,
                                guardando = estado.guardando,
                                combustibleHabitual = combustibleActual,
                                vehiculoActivo = vehiculoActivo,
                                ubicacionUsuario = ubicacionUsuario,
                                visitaActiva = visitaActiva,
                                visitasRecientes = visitasTerminadas.asSequence()
                                    .filter { it.gasolineraID == seleccionada.id }
                                    .take(3).toList(),
                                resumenVisitas = resumenesVisitas[seleccionada.id],
                                onLlegar = { viewModel.iniciarVisita(usuarioActivo.id, seleccionada.id) },
                                onSalir = { visitaID -> viewModel.finalizarVisita(usuarioActivo.id, visitaID) },
                                onVerVisitaActiva = {
                                    estacionDeVisita?.let { gasolineraSeleccionadaId = it.id }
                                },
                                hablandoEstaEstacion = narrador.hablando && narrador.estacionHablandoId == seleccionada.id,
                                onPlaticar = { platicarEstacionAlConductor(actuales, seleccionada) },
                                onEditar = {
                                    if (!seleccionada.esDeApi) {
                                        pantalla = "editar"
                                    }
                                },
                                onCalcular = { pantalla = "calcular-estacion" },
                                onReportar = { pantalla = "reportar-estacion" },
                                onEvaluar = { pantalla = "evaluar-estacion" },
                                onEliminar = { viewModel.eliminarGasolinera(seleccionada.id) }
                            )
                        } else {
                            PantallaRegistro(
                                guardando = estado.guardando,
                                gasolineraEditar = seleccionada,
                                ubicacionActual = ubicacionUsuario,
                                onUbicacionObtenida = { ubicacionUsuario = it },
                                onGuardar = viewModel::guardarGasolinera
                            )
                        }
                    }

                    "registrar" -> PantallaRegistro(
                        guardando = estado.guardando,
                        ubicacionActual = ubicacionUsuario,
                        onUbicacionObtenida = { ubicacionUsuario = it },
                        onGuardar = viewModel::guardarGasolinera
                    )

                    "comparador" -> PantallaComparador(
                        listaGasolineras = gasolineras,
                        combustibleHabitual = combustibleActual,
                        onVerDetalle = { abrirDetalleDesde("comparador", it) }
                    )

                    "servicio", "evaluar-estacion" -> PantallaServicio(
                        listaGasolineras = gasolineras,
                        gasolineraInicialId = gasolineraSeleccionadaId.takeIf { pantalla == "evaluar-estacion" },
                        listaEvaluaciones = actuales.evaluaciones,
                        guardando = estado.guardando,
                        evaluacionGuardada = guardadoEnFormulario,
                        onAtenderGuardado = ::atenderGuardadoEnFormulario,
                        onGuardar = viewModel::guardarEvaluacion
                    )

                    "saturacion", "reportar-estacion" -> PantallaSaturacion(
                        listaGasolineras = gasolineras,
                        gasolineraInicialId = gasolineraSeleccionadaId.takeIf { pantalla == "reportar-estacion" },
                        listaReportes = actuales.reportes,
                        guardando = estado.guardando,
                        reporteGuardado = guardadoEnFormulario,
                        onAtenderGuardado = ::atenderGuardadoEnFormulario,
                        onGuardar = viewModel::guardarReporte
                    )

                    "calculadora" -> PantallaCalculadora(
                        listaGasolineras = gasolineras,
                        combustibleHabitual = combustibleActual,
                        vehiculoActivo = vehiculoActivo,
                        ubicacionUsuario = ubicacionUsuario,
                        preferencias = preferencias,
                        destinoActivo = actuales.destinoActivo,
                        resumenesVisitas = resumenesVisitas,
                        onUbicacionActualizada = { ubicacionUsuario = it }
                    )

                    "calcular-estacion" -> PantallaCalculadora(
                        listaGasolineras = gasolineras,
                        gasolineraInicial = seleccionada,
                        combustibleHabitual = combustibleActual,
                        vehiculoActivo = vehiculoActivo,
                        ubicacionUsuario = ubicacionUsuario,
                        preferencias = preferencias,
                        destinoActivo = actuales.destinoActivo,
                        resumenesVisitas = resumenesVisitas,
                        onUbicacionActualizada = { ubicacionUsuario = it }
                    )

                    "recomendaciones" -> PantallaRecomendaciones(
                        listaGasolineras = gasolineras,
                        listaEvaluaciones = actuales.evaluaciones,
                        listaReportes = actuales.reportes,
                        preferencias = preferencias,
                        combustibleHabitual = combustibleActual,
                        vehiculoActivo = vehiculoActivo,
                        ubicacionUsuario = ubicacionUsuario,
                        destinoActivo = actuales.destinoActivo,
                        resumenesVisitas = resumenesVisitas,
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
