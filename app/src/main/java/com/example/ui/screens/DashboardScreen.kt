package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Pending
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ServiceOrder
import com.example.ui.WorkshopScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    orders: List<ServiceOrder>,
    onNavigate: (WorkshopScreen) -> Unit,
    onFilterSelect: (String) -> Unit,
    onGenerateCouponCode: () -> String,
    onSaveCoupon: suspend (String, String, String, String) -> Unit
) {
    var showCouponDialog by remember { mutableStateOf(false) }

    val countNew = orders.count { it.status == "Nueva" }
    val countReview = orders.count { it.status == "En revisión" }
    val countQuoted = orders.count { it.status == "Cotizada" }
    val countRepair = orders.count { it.status == "En reparación" }
    val countReady = orders.count { it.status == "Lista" }
    val countDelivered = orders.count { it.status == "Entregada" }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("FMS Taller - Panel Principal", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { showCouponDialog = true }) {
                        Icon(Icons.Default.CardGiftcard, contentDescription = "Nuevo cupón", tint = Color.White)
                    }
                    IconButton(onClick = { onNavigate(WorkshopScreen.SETTINGS) }) {
                        Icon(Icons.Default.Settings, contentDescription = "Configuración", tint = Color.White)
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
                onClick = { onNavigate(WorkshopScreen.MANUAL_ORDER) },
                containerColor = Color(0xFFFF6600),
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = "Alta manual de orden")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF111111)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Gestión Interna de Taller", color = Color(0xFFFF6600), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Total de Órdenes: ${orders.size}", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onFilterSelect("Todas")
                                onNavigate(WorkshopScreen.ORDER_LIST)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6600)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ListAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ver Órdenes", fontSize = 13.sp)
                        }

                        Button(
                            onClick = { showCouponDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = Color(0xFFFF6600), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nuevo Cupón", color = Color(0xFF111111), fontSize = 13.sp)
                        }
                    }
                }
            }

            Text("Contadores Rápidos", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF111111))

            // Grid of counters
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    CounterCard(
                        title = "Nuevas",
                        count = countNew,
                        icon = Icons.Default.NewReleases,
                        color = Color(0xFF2196F3)
                    ) {
                        onFilterSelect("Nueva")
                        onNavigate(WorkshopScreen.ORDER_LIST)
                    }
                }
                item {
                    CounterCard(
                        title = "En Diagnóstico",
                        count = countReview,
                        icon = Icons.Default.Pending,
                        color = Color(0xFFFF9800)
                    ) {
                        onFilterSelect("En revisión")
                        onNavigate(WorkshopScreen.ORDER_LIST)
                    }
                }
                item {
                    CounterCard(
                        title = "Cotizadas",
                        count = countQuoted,
                        icon = Icons.Default.RequestQuote,
                        color = Color(0xFF9C27B0)
                    ) {
                        onFilterSelect("Cotizada")
                        onNavigate(WorkshopScreen.ORDER_LIST)
                    }
                }
                item {
                    CounterCard(
                        title = "En Reparación",
                        count = countRepair,
                        icon = Icons.Default.Build,
                        color = Color(0xFFE91E63)
                    ) {
                        onFilterSelect("En reparación")
                        onNavigate(WorkshopScreen.ORDER_LIST)
                    }
                }
                item {
                    CounterCard(
                        title = "Listas",
                        count = countReady,
                        icon = Icons.Default.CheckCircle,
                        color = Color(0xFF4CAF50)
                    ) {
                        onFilterSelect("Lista")
                        onNavigate(WorkshopScreen.ORDER_LIST)
                    }
                }
                item {
                    CounterCard(
                        title = "Entregadas",
                        count = countDelivered,
                        icon = Icons.Default.CheckCircle,
                        color = Color(0xFF607D8B)
                    ) {
                        onFilterSelect("Entregada")
                        onNavigate(WorkshopScreen.ORDER_LIST)
                    }
                }
            }
        }

        if (showCouponDialog) {
            NewCouponDialog(
                onDismiss = { showCouponDialog = false },
                onGenerateCode = onGenerateCouponCode,
                onSaveCoupon = onSaveCoupon
            )
        }
    }
}

@Composable
fun CounterCard(
    title: String,
    count: Int,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(title, fontSize = 12.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text("$count", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color(0xFF111111))
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(color.copy(alpha = 0.15f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = color)
            }
        }
    }
}
