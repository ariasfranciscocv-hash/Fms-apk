package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.WorkshopScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualOrderScreen(
    prefillName: String = "",
    prefillPhone: String = "",
    prefillClientId: String = "",
    onSaveOrder: (name: String, phone: String, vehicle: String, category: String, fault: String, clientId: String) -> Unit,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    var clientName by remember(prefillName) { mutableStateOf(prefillName) }
    var clientPhone by remember(prefillPhone) { mutableStateOf(prefillPhone) }
    var vehicleInfo by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Hojalatería y Pintura") }
    var faultOrService by remember { mutableStateOf("") }

    val categories = listOf("Hojalatería y Pintura", "Diagnóstico Motor", "Diagnóstico Frenos", "Limpieza y Detallado", "Otro")
    var expandedCat by remember { mutableStateOf(false) }

    val phoneValid = clientPhone.length == 10 && clientPhone.all { it.isDigit() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Alta Manual de Orden", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
                    if (clientName.isNotBlank() && phoneValid && vehicleInfo.isNotBlank()) {
                        onSaveOrder(clientName, clientPhone, vehicleInfo, category, faultOrService, prefillClientId)
                        onSaved()
                    }
                },
                containerColor = if (phoneValid) Color(0xFFFF6600) else Color.Gray,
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
                onValueChange = { if (it.length <= 10 && it.all { c -> c.isDigit() }) clientPhone = it },
                label = { Text("WhatsApp del Cliente (10 dígitos) *") },
                placeholder = { Text("Ej. 4421234567") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = clientPhone.isNotEmpty() && !phoneValid,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp)
            )
            if (clientPhone.isNotEmpty() && !phoneValid) {
                Text("Debe ingresar exactamente 10 dígitos numéricos.", color = MaterialTheme.colorScheme.error, fontSize = 11.sp)
            }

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
