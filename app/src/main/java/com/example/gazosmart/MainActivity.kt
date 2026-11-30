package com.example.gazosmart

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gazosmart.model.EvaluacionServicio
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.model.ReporteSaturacion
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
import kotlinx.coroutines.launch


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GAZOSMARTTheme {

                PantallaPrincipal()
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
fun PantallaPrincipal(modifier: Modifier= Modifier){
    var pantalla by remember { mutableStateOf("inicio") }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var listaGasolineras = remember { arrayOfNulls<Gasolinera>(size = 30) }
    var totalGasolineras by remember {mutableStateOf(0)}
    var siguienteIDGasolinera by remember { mutableStateOf(0)}
    var versionDatos by remember { mutableStateOf(0)}
    val context = LocalContext.current
    var gasolineraSeleccionada by remember { mutableStateOf<Gasolinera?>(null) }

    val listaEvaluaciones = remember {arrayOfNulls<EvaluacionServicio>(size = 150)}
    var totalEvaluaciones by remember {mutableStateOf(0)}
    var siguienteIDEvaluacion by remember { mutableStateOf(0) }

    val listaReportes = remember { arrayOfNulls<ReporteSaturacion>(size = 150) }
    var totalReportes by remember { mutableStateOf(0) }
    var siguienteIDReporte by remember {mutableStateOf(0)}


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
            Column(modifier.fillMaxSize().padding(innerPadding)) {
                when (pantalla){
                    "inicio" -> {
                        PantallaInicio(
                            listaGasolineras = listaGasolineras,
                            totalGasolineras = totalGasolineras,
                            listaEvaluaciones = listaEvaluaciones,
                            totalEvaluaciones = totalEvaluaciones,
                            versionDatos = versionDatos,
                            onIr = { pantalla = it }
                        )

                    }


                    "catalogo" -> {
                        PantallaCatalogo(
                            listaGasolineras = listaGasolineras,
                            totalGasolineras = totalGasolineras,
                            versionDatos = versionDatos,
                            listaReportes = listaReportes,
                            totalReportes = totalReportes,
                            listaEvaluaciones = listaEvaluaciones,
                            totalEvaluaciones = totalEvaluaciones,
                            onVerDetalle = { gasolinera ->
                                gasolineraSeleccionada = gasolinera
                                pantalla = "detalle"
                            }
                        )
                    }


                    "detalle"->{
                        val gasolinera = gasolineraSeleccionada

                        if (gasolinera != null) {

                            PantallaDetalle(
                                gasolinera = gasolinera,

                                onEditar = {
                                    pantalla = "editar"
                                },

                                onEliminar = {

                                    val eliminado = eliminarGasolinera(
                                        lista = listaGasolineras,
                                        total = totalGasolineras,
                                        id = gasolinera.id
                                    )


                                    if (eliminado) {

                                        totalGasolineras--

                                        totalEvaluaciones = eliminarEvaluacionesGasolinera(
                                            lista = listaEvaluaciones,
                                            total = totalEvaluaciones,
                                            gasolineraID = gasolinera.id
                                        )

                                        totalReportes = eliminarReportesGasolinera(
                                            lista = listaReportes,
                                            total = totalReportes,
                                            gasolineraID = gasolinera.id
                                        )

                                        versionDatos++

                                        gasolineraSeleccionada = null
                                        pantalla = "catalogo"

                                        Toast.makeText(
                                            context,
                                            "Gasolinera eliminada correctamente",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    else {
                                        Toast.makeText(
                                            context,
                                            "No se pudo eliminar la gasolinera",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            )
                        }

                    }

                    "editar" -> {

                        val gasolinera = gasolineraSeleccionada

                        if (gasolinera != null) {

                            PantallaRegistro(
                                siguienteIDGasolinera = siguienteIDGasolinera,
                                gasolineraEditar = gasolinera,

                                onGuardar = { modificada ->

                                    val actualizado = modificarGasolinera(
                                        lista = listaGasolineras,
                                        total = totalGasolineras,
                                        modificada = modificada
                                    )

                                    if (actualizado) {
                                        versionDatos++

                                        Toast.makeText(
                                            context,
                                            "Gasolinera modificada correctamente",
                                            Toast.LENGTH_SHORT
                                        ).show()

                                        pantalla = "detalle"

                                    } else {
                                        Toast.makeText(
                                            context,
                                            "No se pudo modificar la gasolinera",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            )
                        }
                    }

                    "registrar"->{
                        PantallaRegistro(siguienteIDGasolinera = siguienteIDGasolinera,
                            onGuardar = { nuevaGasolinera ->
                                val registrado = registrarGasolinera(
                                    lista = listaGasolineras,
                                    total= totalGasolineras,
                                    nueva= nuevaGasolinera
                                )

                                if(registrado){
                                    totalGasolineras++
                                    siguienteIDGasolinera++
                                    versionDatos++

                                    Toast.makeText(
                                        context,
                                        "Gasolinera registrada correctamente",
                                        Toast.LENGTH_SHORT
                                    ).show()

                                    pantalla="catalogo"
                                }else{
                                    Toast.makeText(
                                        context,
                                        "No se pudo registrar la gasolinera",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }

                        )
                    }

                    "comparador"->{
                        PantallaComparador(
                            listaGasolineras = listaGasolineras,
                            totalGasolineras = totalGasolineras,
                            versionDatos = versionDatos
                        )
                    }


                    "servicio" -> {

                        PantallaServicio (
                            listaGasolineras = listaGasolineras,
                            totalGasolineras = totalGasolineras,
                            listaEvaluaciones = listaEvaluaciones,
                            totalEvaluaciones = totalEvaluaciones,
                            siguienteIDEvaluacion = siguienteIDEvaluacion,

                            onGuardar = { nuevaEvaluacion ->

                                val registrado = registrarEvaluacion(
                                    listaEvaluaciones = listaEvaluaciones,
                                    totalEvaluaciones = totalEvaluaciones,
                                    nueva = nuevaEvaluacion,
                                    listaGasolineras = listaGasolineras,
                                    totalGasolineras = totalGasolineras
                                )

                                if (registrado) {
                                    totalEvaluaciones++
                                    siguienteIDEvaluacion++
                                    versionDatos++

                                    Toast.makeText(
                                        context,
                                        "Evaluación registrada correctamente",
                                        Toast.LENGTH_SHORT
                                    ).show()

                                } else {
                                    Toast.makeText(
                                        context,
                                        "No se pudo registrar la evaluación",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }

                                registrado
                            }
                        )
                    }



                    "saturacion" -> {

                        PantallaSaturacion (
                            listaGasolineras = listaGasolineras,
                            totalGasolineras = totalGasolineras,
                            listaReportes = listaReportes,
                            totalReportes = totalReportes,
                            siguienteIDReporte = siguienteIDReporte,

                            onGuardar = { nuevoReporte ->

                                val registrado = registrarReporteSaturacion(
                                    listaReportes = listaReportes,
                                    totalReportes = totalReportes,
                                    nuevo = nuevoReporte,
                                    listaGasolineras = listaGasolineras,
                                    totalGasolineras = totalGasolineras
                                )

                                if (registrado) {
                                    totalReportes++
                                    siguienteIDReporte++
                                    versionDatos++

                                    Toast.makeText(
                                        context,
                                        "Reporte registrado correctamente",
                                        Toast.LENGTH_SHORT
                                    ).show()

                                } else {
                                    Toast.makeText(
                                        context,
                                        "No se pudo registrar el reporte",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }

                                registrado
                            }
                        )
                    }


                    "calculadora"->{
                        PantallaCalculadora(
                            listaGasolineras = listaGasolineras,
                            totalGasolineras = totalGasolineras,
                            versionDatos = versionDatos
                        )
                    }

                    "recomendaciones"->{
                        PantallaRecomendaciones(
                            listaGasolineras = listaGasolineras,
                            totalGasolineras = totalGasolineras,
                            listaEvaluaciones = listaEvaluaciones,
                            totalEvaluaciones = totalEvaluaciones,
                            listaReportes = listaReportes,
                            totalReportes = totalReportes,
                            versionDatos = versionDatos
                        )
                    }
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