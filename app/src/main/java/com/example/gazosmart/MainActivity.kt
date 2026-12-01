package com.example.gazosmart

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        GasolineraRepository(GasoSmartDatabase.obtener(applicationContext))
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
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var datos by remember { mutableStateOf<DatosGasolineras?>(null) }
    var errorCarga by remember { mutableStateOf(false) }
    var intentoCarga by remember { mutableStateOf(0) }
    var guardando by remember { mutableStateOf(false) }
    var actualizando by remember { mutableStateOf(false) }
    var mensajeActualizacion by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(repositorio, intentoCarga) {
        errorCarga = false
        try {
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
                mensajeActualizacion =
                    "No se pudieron actualizar los precios. Se conservan los datos guardados."
            } finally {
                actualizando = false
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent ={
            ModalDrawerSheet {
                Text("menu principal",
                    modifier = Modifier.padding(16.dp))

                NavigationDrawerItem(
                    label = {
                        Text("inicio")
                    },
                    selected = pantalla == "inicio",
                    onClick ={
                        pantalla="inicio"
                        scope.launch { drawerState.close() }
                    }
                )

                NavigationDrawerItem(
                    label = {
                        Text("Catalogo")
                    },
                    selected = pantalla == "catalogo",
                    onClick = {
                        pantalla = "catalogo"
                        scope.launch { drawerState.close() }
                    }
                )

                NavigationDrawerItem(
                    label= {
                        Text("Registrar")
                    },
                    selected = pantalla =="registrar",
                    onClick = {
                        pantalla = "registrar"
                        scope.launch { drawerState.close() }
                    }
                )

                NavigationDrawerItem(
                    label = {
                        Text("Comparador de precios")
                    },
                    selected = pantalla == "comparador",
                    onClick = {
                        pantalla="comparador"
                        scope.launch { drawerState.close() }
                    }
                )

                NavigationDrawerItem(
                    label = {
                        Text("Servicio")
                    },
                    selected = pantalla =="servicio",
                    onClick = {
                        pantalla="servicio"
                        scope.launch { drawerState.close() }
                    }
                )

                NavigationDrawerItem(
                    label = {
                        Text("Saturacion")
                    },
                    selected = pantalla =="saturacion",
                    onClick = {
                        pantalla="saturacion"
                        scope.launch { drawerState.close() }
                    }
                )

                NavigationDrawerItem(
                    label = {
                        Text("Calculadora")
                    },
                    selected = pantalla =="calculadora",
                    onClick = {
                        pantalla="calculadora"
                        scope.launch { drawerState.close() }
                    }
                )

                NavigationDrawerItem(
                    label = {
                        Text("Recomendaciones")
                    },
                    selected = pantalla =="recomendaciones",
                    onClick = {
                        pantalla="recomendaciones"
                        scope.launch { drawerState.close() }
                    }
                )


            }

        }
    ) {
        Scaffold(modifier = Modifier.fillMaxSize(),
            topBar ={
                MyTopBarV1 (
                    onMenuClick = {
                        scope.launch{
                            if(drawerState.isClosed) drawerState.open() else drawerState.close()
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
            val seleccionada = gasolineras.firstOrNull { it.id == gasolineraSeleccionadaId }
            Column(modifier.fillMaxSize().padding(innerPadding)) {
                when (pantalla) {
                    "inicio" -> PantallaInicio(gasolineras, actuales.evaluaciones, onIr = { pantalla = it })

                    "catalogo" -> PantallaCatalogo(
                        listaGasolineras = gasolineras,
                        listaReportes = actuales.reportes,
                        listaEvaluaciones = actuales.evaluaciones,
                        actualizando = actualizando,
                        mensajeActualizacion = mensajeActualizacion,
                        onActualizar = ::actualizarPrecios,
                        onVerDetalle = { gasolinera ->
                            gasolineraSeleccionadaId = gasolinera.id
                            pantalla = "detalle"
                        }
                    )

                    "detalle", "editar" -> {
                        if (seleccionada == null) {
                            Text("La gasolinera ya no está disponible")
                            Button(onClick = { pantalla = "catalogo" }) { Text("Volver al catálogo") }
                        } else if (pantalla == "detalle") {
                            PantallaDetalle(
                                gasolinera = seleccionada,
                                guardando = guardando,
                                onEditar = { pantalla = "editar" },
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
                            pantalla = "catalogo"
                        }
                    }

                    "comparador" -> PantallaComparador(gasolineras)

                    "servicio" -> PantallaServicio(
                        gasolineras, actuales.evaluaciones, guardando
                    ) { evaluacion, alGuardar ->
                        guardar("Evaluación registrada", { repositorio.guardarEvaluacion(evaluacion) }, alGuardar)
                    }

                    "saturacion" -> PantallaSaturacion(
                        gasolineras, actuales.reportes, guardando
                    ) { reporte, alGuardar ->
                        guardar("Reporte registrado", { repositorio.guardarReporte(reporte) }, alGuardar)
                    }

                    "calculadora" -> PantallaCalculadora(gasolineras)

                    "recomendaciones" -> PantallaRecomendaciones(
                        gasolineras, actuales.evaluaciones, actuales.reportes
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyTopBarV1(onMenuClick: ()-> Unit){
    TopAppBar(
        title = {
            Text(
                text = "GAZOSMART",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

        },
        navigationIcon = {
            IconButton(
                onClick = onMenuClick
            ) {Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = "Abrir menu",
                tint = Color.Black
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