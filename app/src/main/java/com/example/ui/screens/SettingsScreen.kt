package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.WorkshopScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    currentWhatsapp: String,
    currentName: String,
    currentSignature: String,
    userEmail: String?,
    isAdmin: Boolean,
    onSaveSettings: (String, String, String) -> Unit,
    onSignOut: () -> Unit,
    onNavigate: (WorkshopScreen) -> Unit
) {
    var whatsapp by remember(currentWhatsapp) { mutableStateOf(currentWhatsapp) }
    var name by remember(currentName) { mutableStateOf(currentName) }
    var signature by remember(currentSignature) { mutableStateOf(currentSignature) }
    var savedMessage by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configuración del Taller", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { onNavigate(WorkshopScreen.DASHBOARD) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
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
                    onSaveSettings(whatsapp, name, signature)
                    savedMessage = true
                },
                containerColor = Color(0xFFFF6600),
                contentColor = Color.White,
                modifier = Modifier.testTag("save_settings_fab")
            ) {
                Icon(Icons.Default.Save, contentDescription = "Guardar configuración")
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
            Text("Parámetros Oficiales de WhatsApp y Taller", fontSize = 13.sp, color = Color.Gray)

            if (savedMessage) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (isAdmin) "¡Configuración guardada localmente y sincronizada con Firestore!"
                        else "¡Configuración guardada localmente! (Solo administradores actualizan la nube)",
                        color = Color(0xFF2E7D32),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre del Taller") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp)
            )

            OutlinedTextField(
                value = whatsapp,
                onValueChange = { whatsapp = it },
                label = { Text("Número de WhatsApp Oficial (con lada, ej. 52442...)") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp)
            )

            OutlinedTextField(
                value = signature,
                onValueChange = { signature = it },
                label = { Text("Firma o Mensaje Base Opcional") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                shape = RoundedCornerShape(8.dp)
            )

            HorizontalDivider()

            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Sesión de Firebase", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        text = userEmail ?: "Usuario autenticado",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                    Text(
                        text = if (isAdmin) "Rol: Administrador" else "Rol: Estándar",
                        fontSize = 12.sp,
                        color = if (isAdmin) Color(0xFFFF6600) else Color.Gray,
                        fontWeight = FontWeight.Medium
                    )
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cerrar sesión")
                    }
                }
            }
        }
    }
}
