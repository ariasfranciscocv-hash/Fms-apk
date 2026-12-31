package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.Client
import com.example.model.ServiceOrder
import com.example.ui.WorkshopScreen
import com.example.ui.components.WorkshopBottomBar
import com.example.ui.normalizeMxPhone10
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientsScreen(
    clients: List<Client>,
    orders: List<ServiceOrder>,
    searchQuery: String,
    isLoading: Boolean,
    syncError: String?,
    onSearchChange: (String) -> Unit,
    onSelectClient: (Client, Boolean) -> Unit,
    onCreateClient: suspend (String, String, String, String, String) -> String,
    onUpdateClient: suspend (String, String, String, String, String, String) -> Unit,
    onDeleteClient: (String) -> Unit,
    onNavigate: (WorkshopScreen) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showFormDialog by remember { mutableStateOf(false) }
    var editingClient by remember { mutableStateOf<Client?>(null) }
    var clientToDelete by remember { mutableStateOf<Client?>(null) }

    val registeredPhones = remember(clients) {
        clients.flatMap { listOf(normalizeMxPhone10(it.phone), normalizeMxPhone10(it.altPhone)) }
            .filter { it.isNotBlank() }
            .toSet()
    }
    val registeredIds = remember(clients) { clients.map { it.id }.toSet() }

    // Group clients appearing in "solicitudes" that are not yet saved in "clientes"
    val derivedClients = remember(orders, registeredPhones, registeredIds) {
        val grouped = linkedMapOf<String, Client>()
        orders.forEach { order ->
            val normPhone = normalizeMxPhone10(order.clientPhone)
            val alreadyRegistered = (order.clientId.isNotBlank() && order.clientId in registeredIds) ||
                (normPhone.isNotBlank() && normPhone in registeredPhones)
            if (!alreadyRegistered && (order.clientName.isNotBlank() || normPhone.isNotBlank())) {
                val key = normPhone.ifBlank { order.clientName.lowercase() }
                if (key !in grouped) {
                    grouped[key] = Client(
                        id = order.clientId.ifBlank { "SOL_$key" },
                        name = order.clientName.ifBlank { "Cliente sin nombre" },
                        phone = order.clientPhone
                    )
                }
            }
        }
        grouped.values.toList()
    }

    val filteredRegistered = remember(clients, searchQuery) {
        if (searchQuery.isBlank()) clients
        else clients.filter {
            it.name.contains(searchQuery, true) ||
                it.phone.contains(searchQuery, true) ||
                it.altPhone.contains(searchQuery, true) ||
                it.email.contains(searchQuery, true)
        }
    }

    val filteredDerived = remember(derivedClients, searchQuery) {
        if (searchQuery.isBlank()) derivedClients
        else derivedClients.filter {
            it.name.contains(searchQuery, true) ||
                it.phone.contains(searchQuery, true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Clientes", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF111111),
                    titleContentColor = Color.White
                )
            )
        },
        bottomBar = {
            WorkshopBottomBar(
                currentScreen = WorkshopScreen.CLIENTS,
                onNavigate = onNavigate
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingClient = null
                    showFormDialog = true
                },
                containerColor = Color(0xFFFF6600),
                contentColor = Color.White,
                modifier = Modifier.testTag("clients_fab_add")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Nuevo cliente")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Buscar por nombre o teléfono...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clients_search_input"),
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFFFF6600),
                    unfocusedBorderColor = Color.LightGray
                )
            )

            if (syncError != null) {
                Surface(
                    color = Color(0xFFFFEBEE),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Error de conexión Firestore: $syncError",
                        color = Color(0xFFB71C1C),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (isLoading && derivedClients.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFFFF6600))
                }
            } else if (filteredRegistered.isEmpty() && filteredDerived.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No se encontraron clientes.", color = Color.Gray, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    if (filteredRegistered.isNotEmpty()) {
                        item {
                            Text(
                                text = "CLIENTES REGISTRADOS (${filteredRegistered.size})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFF6600),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(filteredRegistered, key = { "reg_${it.id}" }) { client ->
                            val orderCount = countOrdersForClient(orders, client)
                            ClientListCard(
                                client = client,
                                orderCount = orderCount,
                                isRegistered = true,
                                onClick = { onSelectClient(client, true) },
                                onEdit = {
                                    editingClient = client
                                    showFormDialog = true
                                },
                                onDelete = { clientToDelete = client },
                                onQuickSave = {}
                            )
                        }
                    }

                    if (filteredDerived.isNotEmpty()) {
                        item {
                            Text(
                                text = "DESDE SOLICITUDES (${filteredDerived.size})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Gray,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }
                        items(filteredDerived, key = { "der_${it.id}_${it.phone}" }) { client ->
                            val orderCount = countOrdersForClient(orders, client)
                            ClientListCard(
                                client = client,
                                orderCount = orderCount,
                                isRegistered = false,
                                onClick = { onSelectClient(client, false) },
                                onEdit = {},
                                onDelete = {},
                                onQuickSave = {
                                    scope.launch {
                                        try {
                                            onCreateClient(client.name, client.phone, "", "", "")
                                            Toast.makeText(context, "Cliente guardado en \"clientes\"", Toast.LENGTH_SHORT).show()
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        val currentEdit = editingClient
        ClientFormDialog(
            initialClient = currentEdit,
            onDismiss = {
                showFormDialog = false
                editingClient = null
            },
            onSave = { name, phone, altPhone, email, notes ->
                if (currentEdit == null) {
                    onCreateClient(name, phone, altPhone, email, notes)
                } else {
                    onUpdateClient(currentEdit.id, name, phone, altPhone, email, notes)
                }
            }
        )
    }

    clientToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { clientToDelete = null },
            title = { Text("Eliminar cliente", fontWeight = FontWeight.Bold) },
            text = {
                Text("¿Eliminar a \"${target.name}\" del registro de clientes? Sus solicitudes anteriores no se borrarán.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteClient(target.id)
                        clientToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_client_button")
                ) {
                    Text("Eliminar", color = Color(0xFFD32F2F), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { clientToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

fun countOrdersForClient(orders: List<ServiceOrder>, client: Client): Int {
    return filterOrdersForClient(orders, client).size
}

fun filterOrdersForClient(orders: List<ServiceOrder>, client: Client): List<ServiceOrder> {
    val normPhone = normalizeMxPhone10(client.phone)
    val normAlt = normalizeMxPhone10(client.altPhone)
    return orders.filter { order ->
        val orderPhone = normalizeMxPhone10(order.clientPhone)
        (client.id.isNotBlank() && !client.id.startsWith("SOL_") && order.clientId == client.id) ||
            (normPhone.isNotBlank() && orderPhone == normPhone) ||
            (normAlt.isNotBlank() && orderPhone == normAlt)
    }
}

@Composable
private fun ClientListCard(
    client: Client,
    orderCount: Int,
    isRegistered: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onQuickSave: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("client_card_${client.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        if (isRegistered) Color(0xFFFF6600).copy(alpha = 0.14f) else Color.LightGray.copy(alpha = 0.35f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = if (isRegistered) Color(0xFFFF6600) else Color.Gray
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = client.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color(0xFF111111)
                )
                Text(
                    text = "WhatsApp: ${client.phone}",
                    fontSize = 12.sp,
                    color = Color.DarkGray
                )
                if (client.altPhone.isNotBlank()) {
                    Text(
                        text = "Alternativo: ${client.altPhone}",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
                Text(
                    text = "$orderCount solicitud(es)",
                    fontSize = 11.sp,
                    color = Color(0xFFFF6600),
                    fontWeight = FontWeight.Medium
                )
            }

            if (isRegistered) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar cliente", tint = Color(0xFF111111))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar cliente", tint = Color(0xFFD32F2F))
                    }
                }
            } else {
                TextButton(
                    onClick = onQuickSave,
                    modifier = Modifier.testTag("quick_save_client_${client.phone}")
                ) {
                    Icon(
                        Icons.Default.PersonAdd,
                        contentDescription = "Guardar en clientes",
                        tint = Color(0xFFFF6600),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Guardar", color = Color(0xFFFF6600), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ClientFormDialog(
    initialClient: Client? = null,
    isSavingNewFromDerived: Boolean = false,
    onDismiss: () -> Unit,
    onSave: suspend (name: String, phone: String, altPhone: String, email: String, notes: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEdit = initialClient != null && !isSavingNewFromDerived

    var name by remember { mutableStateOf(initialClient?.name.orEmpty()) }
    var phone by remember { mutableStateOf(initialClient?.phone.orEmpty()) }
    var altPhone by remember { mutableStateOf(initialClient?.altPhone.orEmpty()) }
    var email by remember { mutableStateOf(initialClient?.email.orEmpty()) }
    var notes by remember { mutableStateOf(initialClient?.notes.orEmpty()) }
    var isLoading by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = { if (!isLoading) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isEdit) "Editar Cliente" else "Registrar Cliente",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF111111)
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre completo *") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_name_input"),
                    shape = RoundedCornerShape(8.dp),
                    enabled = !isLoading,
                    singleLine = true
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { c -> c.isDigit() || c == '+' || c == ' ' } },
                    label = { Text("WhatsApp principal *") },
                    placeholder = { Text("Ej. 4421234567") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_phone_input"),
                    shape = RoundedCornerShape(8.dp),
                    enabled = !isLoading,
                    singleLine = true
                )

                OutlinedTextField(
                    value = altPhone,
                    onValueChange = { altPhone = it.filter { c -> c.isDigit() || c == '+' || c == ' ' } },
                    label = { Text("WhatsApp alternativo (opcional)") },
                    placeholder = { Text("Ej. 4429876543") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_alt_phone_input"),
                    shape = RoundedCornerShape(8.dp),
                    enabled = !isLoading,
                    singleLine = true
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Correo electrónico") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_email_input"),
                    shape = RoundedCornerShape(8.dp),
                    enabled = !isLoading,
                    singleLine = true
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas del cliente") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("client_notes_input"),
                    shape = RoundedCornerShape(8.dp),
                    minLines = 2,
                    enabled = !isLoading
                )

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFFFF6600))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, enabled = !isLoading) {
                        Text("Cancelar", color = Color.Gray)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isBlank() || phone.isBlank()) {
                                Toast.makeText(context, "Nombre y WhatsApp principal son obligatorios", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isLoading = true
                            scope.launch {
                                try {
                                    onSave(name.trim(), phone.trim(), altPhone.trim(), email.trim(), notes.trim())
                                    Toast.makeText(
                                        context,
                                        if (isEdit) "Cliente actualizado" else "Cliente guardado",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onDismiss()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                                } finally {
                                    isLoading = false
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6600)),
                        shape = RoundedCornerShape(8.dp),
                        enabled = !isLoading,
                        modifier = Modifier.testTag("save_client_button")
                    ) {
                        Text(if (isEdit) "Actualizar" else "Guardar", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
