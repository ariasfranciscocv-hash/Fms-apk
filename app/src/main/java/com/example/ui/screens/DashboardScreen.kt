package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ServiceOrder
import com.example.ui.WorkshopScreen
import com.example.ui.components.WorkshopBottomBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    orders: List<ServiceOrder>,
    couponsCount: Int,
    isLoading: Boolean,
    syncError: String?,
    userEmail: String?,
    isAdmin: Boolean,
    onNavigate: (WorkshopScreen) -> Unit,
    onFilterSelect: (String) -> Unit,
    onGenerateCouponCode: () -> String,
    onSaveCoupon: suspend (
        codigo: String,
        titulo: String,
        descuento: String,
        imagenUrl: String,
        fechaVencimiento: String,
        description: String,
        activo: Boolean
    ) -> Unit,
    onSignOut: () -> Unit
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
                title = { Text("FMS Taller", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(
                        onClick = { showCouponDialog = true },
                        modifier = Modifier.testTag("toolbar_new_coupon_button")
                    ) {
                        Icon(Icons.Default.CardGiftcard, contentDescription = "Nuevo cupón", tint = Color.White)
                    }
                    IconButton(
                        onClick = { onNavigate(WorkshopScreen.SETTINGS) },
                        modifier = Modifier.testTag("toolbar_settings_button")
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Configuración", tint = Color.White)
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("toolbar_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Cerrar sesión", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF111111),
                    titleContentColor = Color.White
                )
            )
        },
        bottomBar = {
            WorkshopBottomBar(
                currentScreen = WorkshopScreen.DASHBOARD,
                onNavigate = onNavigate
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onNavigate(WorkshopScreen.MANUAL_ORDER) },
                containerColor = Color(0xFFFF6600),
                contentColor = Color.White,
                modifier = Modifier.testTag("new_manual_order_fab")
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isAdmin) "Administrador • Firebase" else "Conectado a Firebase",
                            color = Color(0xFFFF6600),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = if (syncError == null) Icons.Default.CloudDone else Icons.Default.CloudOff,
                            contentDescription = if (syncError == null) "Firebase conectado" else "Error de sincronización",
                            tint = if (syncError == null) Color(0xFF4CAF50) else Color(0xFFFF8A80),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = userEmail,
                            color = Color(0xFFB0B0B5),
                            fontSize = 11.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (isLoading) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                color = Color(0xFFFF6600),
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text("Sincronizando órdenes...", color = Color.White, fontSize = 14.sp)
                        }
                    } else {
                        Text(
                            text = "Órdenes: ${orders.size}  •  Cupones: $couponsCount",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onFilterSelect("Todas")
                                onNavigate(WorkshopScreen.ORDER_LIST)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6600)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("view_orders_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ListAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ver Órdenes", fontSize = 13.sp)
                        }

                        Button(
                            onClick = { showCouponDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("new_coupon_button")
                        ) {
                            Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = Color(0xFFFF6600), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nuevo Cupón", color = Color(0xFF111111), fontSize = 13.sp)
                        }
                    }
                }
            }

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

            Text("Contadores Rápidos", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color(0xFF111111))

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
