package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.WorkshopScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualOrderScreen(
    onSaveOrder: (String, String, String, String, String) -> Unit,
    onNavigate: (WorkshopScreen) -> Unit
) {
    var clientName by remember { mutableStateOf("") }
    var clientPhone by remember { mutableStateOf("") }
    var vehicleInfo by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Hojalatería y Pintura") }
    var faultOrService by remember { mutableStateOf("") }

    val categories = listOf("Hojalatería y Pintura", "Diagnóstico Motor", "Diagnóstico Frenos", "Limpieza y Detallado", "Otro")
    var expandedCat by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Alta Manual de Orden", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { onNavigate(WorkshopScreen.DASHBOARD) }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF111111),
                    titleContentColor = Color.White
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (clientName.isNotBlank() && clientPhone.isNotBlank() && vehicleInfo.isNotBlank()) {
                        onSaveOrder(clientName, clientPhone, vehicleInfo, category, faultOrService)
                        onNavigate(WorkshopScreen.ORDER_LIST)
                    }
                },
                containerColor = Color(0xFFFF6600),
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Check, contentDescription = "Guardar Orden")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Registrar cliente de mostrador o llamada directa", fontSize = 13.sp, color = Color.Gray)

            OutlinedTextField(
                value = clientName,
                onValueChange = { clientName = it },
                label = { Text("Nombre del Cliente *") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp)
            )

            OutlinedTextField(
                value = clientPhone,
                onValueChange = { clientPhone = it },
                label = { Text("Teléfono / WhatsApp *") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp)
            )

            OutlinedTextField(
                value = vehicleInfo,
                onValueChange = { vehicleInfo = it },
                label = { Text("Vehículo (Marca, Modelo, Año, Color) *") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp)
            )

            // Category selector
            Box {
                OutlinedButton(
                    onClick = { expandedCat = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Categoría: $category")
                }
                DropdownMenu(
                    expanded = expandedCat,
                    onDismissRequest = { expandedCat = false }
                ) {
                    categories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = {
                                category = cat
                                expandedCat = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = faultOrService,
                onValueChange = { faultOrService = it },
                label = { Text("Falla Reportada o Servicio Solicitado") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                shape = RoundedCornerShape(8.dp)
            )
        }
    }
}
