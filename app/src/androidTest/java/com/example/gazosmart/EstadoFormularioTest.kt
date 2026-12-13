package com.example.gazosmart

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.gazosmart.model.Gasolinera
import com.example.gazosmart.ui.screens.PantallaSaturacion
import com.example.gazosmart.ui.theme.GAZOSMARTTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EstadoFormularioTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun restauraLosDatosDelReporteAntesDeGuardarlo() {
        val restauracion = StateRestorationTester(compose)
        restauracion.setContent {
            GAZOSMARTTheme {
                PantallaSaturacion(
                    listaGasolineras = listOf(Gasolinera(id = 1, nombre = "Estación de prueba")),
                    listaReportes = emptyList(),
                    guardando = false,
                    reporteGuardado = false,
                    onAtenderGuardado = {},
                    onGuardar = {}
                )
            }
        }
        compose.onNode(hasText("Vehículos en espera") and hasSetTextAction()).performTextInput("3")
        compose.onNode(hasText("Espera estimada (minutos)") and hasSetTextAction()).performTextInput("12")

        restauracion.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("3").assertIsDisplayed()
        compose.onNodeWithText("12").assertIsDisplayed()
    }
}
