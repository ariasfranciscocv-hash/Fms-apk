package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ServiceOrder
import com.example.ui.WorkshopScreen
import com.example.ui.components.WorkshopBottomBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderListScreen(
    orders: List<ServiceOrder>,
    searchQuery: String,
    statusFilter: String,
    onSearchChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onSelectOrder: (ServiceOrder) -> Unit,
    onDeleteOrder: (String) -> Unit,
    onNavigate: (WorkshopScreen) -> Unit
) {
    val filters = listOf("Todas", "Nueva", "En revisión", "Cotizada", "En reparación", "Lista", "Entregada")
    var orderToDelete by remember { mutableStateOf<ServiceOrder?>(null) }

    val filteredOrders = orders.filter { order ->
        val matchesSearch = order.clientName.contains(searchQuery, true) ||
            order.vehicleInfo.contains(searchQuery, true) ||
            order.id.contains(searchQuery, true) ||
            order.clientPhone.contains(searchQuery, true)
        val matchesFilter = statusFilter == "Todas" || order.status == statusFilter
        matchesSearch && matchesFilter
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Órdenes de Servicio", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF111111),
                    titleContentColor = Color.White
                )
            )
        },
        bottomBar = {
            WorkshopBottomBar(
                currentScreen = WorkshopScreen.ORDER_LIST,
                onNavigate = onNavigate
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onNavigate(WorkshopScreen.MANUAL_ORDER) },
                containerColor = Color(0xFFFF6600),
                contentColor = Color.White,
                modifier = Modifier.testTag("orders_fab_add")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Nueva orden")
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
                placeholder = { Text("Buscar por cliente, teléfono, vehículo o folio...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFFFF6600),
                    unfocusedBorderColor = Color.LightGray
                )
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(filters) { filter ->
                    FilterChip(
                        selected = statusFilter == filter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFFF6600),
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            if (filteredOrders.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No se encontraron órdenes.", color = Color.Gray, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 80.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(filteredOrders, key = { it.id }) { order ->
                        OrderCard(
                            order = order,
                            onClick = { onSelectOrder(order) },
                            onDelete = { orderToDelete = order }
                        )
                    }
                }
            }
        }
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
                    modifier = Modifier.testTag("confirm_delete_order_button")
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

@Composable
fun OrderCard(
    order: ServiceOrder,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val statusColor = when (order.status) {
        "Nueva" -> Color(0xFF2196F3)
        "En revisión" -> Color(0xFFFF9800)
        "Cotizada" -> Color(0xFF9C27B0)
        "En reparación" -> Color(0xFFE91E63)
        "Lista" -> Color(0xFF4CAF50)
        else -> Color(0xFF607D8B)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    order.id,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF6600),
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .background(statusColor.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(order.status, color = statusColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_order_${order.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Eliminar cotización",
                            tint = Color(0xFFD32F2F)
                        )
                    }
                }
            }

            Text(order.clientName, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF111111))
            Text(order.vehicleInfo, fontSize = 13.sp, color = Color.DarkGray)

            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(order.category, fontSize = 12.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
                Text(order.date, fontSize = 12.sp, color = Color.Gray)
            }
        }
    }
}
