package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Client
import com.example.model.ServiceOrder
import com.example.ui.buildWhatsAppUrl

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientProfileScreen(
    client: Client,
    isRegistered: Boolean,
    allOrders: List<ServiceOrder>,
    onBack: () -> Unit,
    onCreateClient: suspend (String, String, String, String, String) -> String,
    onUpdateClient: suspend (String, String, String, String, String, String) -> Unit,
    onNewQuoteForClient: (Client) -> Unit,
    onSelectOrder: (ServiceOrder) -> Unit,
    onDeleteOrder: (String) -> Unit
) {
    val context = LocalContext.current
    var showEditDialog by remember { mutableStateOf(false) }
    var orderToDelete by remember { mutableStateOf<ServiceOrder?>(null) }

    val clientOrders = remember(allOrders, client) {
        filterOrdersForClient(allOrders, client)
    }

    val openWhatsApp: (String) -> Unit = { phone ->
        try {
            val url = buildWhatsAppUrl(phone)
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(context, "No se pudo abrir WhatsApp en este dispositivo.", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(client.name, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier.testTag("profile_edit_client_button")
                    ) {
                        Icon(
                            imageVector = if (isRegistered) Icons.Default.Edit else Icons.Default.PersonAdd,
                            contentDescription = if (isRegistered) "Editar cliente" else "Guardar cliente",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF111111),
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Contact Info Card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isRegistered) "DATOS DE CONTACTO" else "CLIENTE DESDE SOLICITUDES (SIN REGISTRAR)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF6600)
                    )
                    Text(client.name, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color(0xFF111111))
                    Text("WhatsApp principal: ${client.phone}", fontSize = 13.sp, color = Color.DarkGray)
                    if (client.altPhone.isNotBlank()) {
                        Text("WhatsApp alternativo: ${client.altPhone}", fontSize = 13.sp, color = Color.DarkGray)
                    }
                    if (client.email.isNotBlank()) {
                        Text("Correo: ${client.email}", fontSize = 13.sp, color = Color.DarkGray)
                    }
                    if (client.notes.isNotBlank()) {
                        Text("Notas: ${client.notes}", fontSize = 12.sp, color = Color.Gray)
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Quick WhatsApp buttons
                    Button(
                        onClick = { openWhatsApp(client.phone) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_whatsapp_primary_button")
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("WhatsApp Principal (${client.phone})", fontWeight = FontWeight.Bold)
                    }

                    if (client.altPhone.isNotBlank()) {
                        OutlinedButton(
                            onClick = { openWhatsApp(client.altPhone) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_whatsapp_alt_button")
                        ) {
                            Icon(
                                Icons.Default.Chat,
                                contentDescription = null,
                                tint = Color(0xFF25D366),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "WhatsApp Alternativo (${client.altPhone})",
                                color = Color(0xFF1B5E20),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showEditDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            if (isRegistered) Icons.Default.Edit else Icons.Default.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isRegistered) "Editar datos del cliente" else "Guardar en Clientes")
                    }
                }
            }

            // New Quote Button
            Button(
                onClick = { onNewQuoteForClient(client) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6600)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("profile_new_quote_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Nueva cotización para este cliente", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }

            // Quote / Order History
            Text(
                text = "HISTORIAL DE COTIZACIONES (${clientOrders.size})",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF111111)
            )

            if (clientOrders.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Este cliente aún no tiene cotizaciones o solicitudes.",
                        color = Color.Gray,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                clientOrders.forEach { order ->
                    OrderCard(
                        order = order,
                        onClick = { onSelectOrder(order) },
                        onDelete = { orderToDelete = order }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showEditDialog) {
        ClientFormDialog(
            initialClient = client,
            isSavingNewFromDerived = !isRegistered,
            onDismiss = { showEditDialog = false },
            onSave = { name, phone, altPhone, email, notes ->
                if (isRegistered) {
                    onUpdateClient(client.id, name, phone, altPhone, email, notes)
                } else {
                    onCreateClient(name, phone, altPhone, email, notes)
                }
            }
        )
    }

    orderToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { orderToDelete = null },
            title = { Text("Eliminar cotización", fontWeight = FontWeight.Bold) },
            text = { Text("¿Eliminar esta cotización? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteOrder(target.id)
                        orderToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_profile_order_button")
                ) {
                    Text("Eliminar", color = Color(0xFFD32F2F), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { orderToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
