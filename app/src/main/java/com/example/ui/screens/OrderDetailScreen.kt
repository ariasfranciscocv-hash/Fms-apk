package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.model.ServiceOrder
import com.example.ui.WorkshopScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderDetailScreen(
    order: ServiceOrder,
    workshopName: String,
    workshopSignature: String,
    onSave: (String, String, Double, String) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    var selectedStatus by remember { mutableStateOf(order.status) }
    var diagnosis by remember { mutableStateOf(order.diagnosis) }
    var quoteAmountStr by remember { mutableStateOf(if (order.quoteAmount > 0) order.quoteAmount.toString() else "") }
    var internalNotes by remember { mutableStateOf(order.internalNotes) }

    val statuses = listOf("Nueva", "En revisión", "Cotizada", "En reparación", "Lista", "Entregada")
    var expandedStatusDropdown by remember { mutableStateOf(false) }
    val validPhotos = remember(order.photos) { order.photos.filter { it.isNotBlank() } }
    var selectedPhotoUrl by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detalle de Orden: ${order.id}", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("detail_delete_order_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar cotización", tint = Color(0xFFFF8A80))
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
                    val amount = quoteAmountStr.toDoubleOrNull() ?: 0.0
                    onSave(selectedStatus, diagnosis, amount, internalNotes)
                    onBack()
                },
                containerColor = Color(0xFFFF6600),
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Save, contentDescription = "Guardar Cambios")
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
            // Client & Vehicle Info Card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("INFORMACIÓN DEL CLIENTE Y VEHÍCULO", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF6600))
                    Text("Cliente: ${order.clientName}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Teléfono WhatsApp: ${order.clientPhone}", fontSize = 13.sp, color = Color.DarkGray)
                    Text("Vehículo: ${order.vehicleInfo}", fontSize = 13.sp, color = Color.DarkGray)
                    Text("Categoría: ${order.category}", fontSize = 12.sp, color = Color.Gray)
                    Text("Falla / Servicio: ${order.faultOrService}", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("Fecha de solicitud: ${order.date}", fontSize = 11.sp, color = Color.Gray)
                }
            }

            // Attached Photos (Cloudinary URLs)
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("attached_photos_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (validPhotos.isEmpty()) "FOTOS ADJUNTAS" else "FOTOS ADJUNTAS (${validPhotos.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFF6600)
                    )
                    if (validPhotos.isEmpty()) {
                        Text(
                            text = "No hay fotos adjuntas en esta orden.",
                            fontSize = 13.sp,
                            color = Color.Gray
                        )
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(validPhotos) { index, photoUrl ->
                                AsyncImage(
                                    model = photoUrl,
                                    contentDescription = "Foto adjunta ${index + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(160.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFF2F2F4))
                                        .clickable { selectedPhotoUrl = photoUrl }
                                        .testTag("order_photo_item_$index")
                                )
                            }
                        }
                    }
                }
            }

            // Status Selector
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ESTADO DE LA ORDEN", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF6600))
                    
                    Box {
                        OutlinedButton(
                            onClick = { expandedStatusDropdown = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Estado actual: $selectedStatus")
                        }
                        DropdownMenu(
                            expanded = expandedStatusDropdown,
                            onDismissRequest = { expandedStatusDropdown = false }
                        ) {
                            statuses.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(st) },
                                    onClick = {
                                        selectedStatus = st
                                        expandedStatusDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Technical Diagnosis, Quote & Internal Notes
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("GESTIÓN TÉCNICA DEL TALLER", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF6600))

                    OutlinedTextField(
                        value = diagnosis,
                        onValueChange = { diagnosis = it },
                        label = { Text("Diagnóstico Técnico") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = quoteAmountStr,
                        onValueChange = { quoteAmountStr = it },
                        label = { Text("Monto de Cotización ($)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = internalNotes,
                        onValueChange = { internalNotes = it },
                        label = { Text("Notas Internas del Taller") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            }

            // WhatsApp Update Button
            Button(
                onClick = {
                    val amount = quoteAmountStr.toDoubleOrNull() ?: 0.0
                    val diagText = if (diagnosis.isNotBlank()) diagnosis else "Pendiente"
                    val msg = "Hola ${order.clientName}, actualización de su orden ${order.id} en $workshopName.\nEstado: $selectedStatus\nDiagnóstico: $diagText\nCotización: $$amount\n\n$workshopSignature\nhttps://fms-automotive.app/orden/${order.id}"
                    val cleanPhone = order.clientPhone.replace(Regex("[^0-9]"), "")
                    val phoneWithCountry = if (cleanPhone.length == 10) "52$cleanPhone" else cleanPhone
                    val waUrl = "https://wa.me/$phoneWithCountry?text=${Uri.encode(msg)}"

                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl))
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        // handle error
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Enviar Actualización por WhatsApp", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
            }
            
            Spacer(modifier = Modifier.height(40.dp))
        }
    }

    selectedPhotoUrl?.let { photoUrl ->
        Dialog(
            onDismissRequest = { selectedPhotoUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .padding(16.dp)
            ) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = "Vista ampliada de foto adjunta",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .align(Alignment.Center)
                )
                IconButton(
                    onClick = { selectedPhotoUrl = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                        .testTag("close_photo_dialog_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar foto",
                        tint = Color.White
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar cotización", fontWeight = FontWeight.Bold) },
            text = { Text("¿Eliminar esta cotización? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(order.id)
                        onBack()
                    },
                    modifier = Modifier.testTag("confirm_delete_detail_order_button")
                ) {
                    Text("Eliminar", color = Color(0xFFD32F2F), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
