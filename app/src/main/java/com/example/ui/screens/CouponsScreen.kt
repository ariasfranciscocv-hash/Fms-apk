package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import coil.compose.AsyncImage
import com.example.model.Coupon
import com.example.ui.WorkshopScreen
import com.example.ui.components.WorkshopBottomBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CouponsScreen(
    coupons: List<Coupon>,
    isLoading: Boolean,
    syncError: String?,
    onNavigate: (WorkshopScreen) -> Unit,
    onGenerateCouponCode: () -> String,
    onCreateCoupon: suspend (String, String, String, String, String, String, Boolean) -> Unit,
    onUpdateCoupon: suspend (String, String, String, String, String, String, Boolean) -> Unit,
    onToggleActive: (String, Boolean) -> Unit,
    onDeleteCoupon: (String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var editingCoupon by remember { mutableStateOf<Coupon?>(null) }
    var couponToDelete by remember { mutableStateOf<Coupon?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cupones y Promociones", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF111111),
                    titleContentColor = Color.White
                )
            )
        },
        bottomBar = {
            WorkshopBottomBar(
                currentScreen = WorkshopScreen.COUPONS,
                onNavigate = onNavigate
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCoupon = null
                    showDialog = true
                },
                containerColor = Color(0xFFFF6600),
                contentColor = Color.White,
                modifier = Modifier.testTag("coupons_fab_add")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Nuevo cupón")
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

            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFFFF6600))
                }
            } else if (coupons.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.CardGiftcard,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            "Aún no hay cupones registrados.",
                            color = Color.Gray,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(coupons, key = { it.id }) { coupon ->
                        CouponManageCard(
                            coupon = coupon,
                            onToggleActive = { active -> onToggleActive(coupon.id, active) },
                            onEdit = {
                                editingCoupon = coupon
                                showDialog = true
                            },
                            onDelete = { couponToDelete = coupon }
                        )
                    }
                }
            }
        }
    }

    if (showDialog) {
        val currentEdit = editingCoupon
        NewCouponDialog(
            initialCoupon = currentEdit,
            onDismiss = {
                showDialog = false
                editingCoupon = null
            },
            onGenerateCode = onGenerateCouponCode,
            onSaveCoupon = { codigo, titulo, descuento, imagenUrl, fechaVencimiento, description, activo ->
                if (currentEdit == null) {
                    onCreateCoupon(codigo, titulo, descuento, imagenUrl, fechaVencimiento, description, activo)
                } else {
                    onUpdateCoupon(currentEdit.id, titulo, descuento, imagenUrl, fechaVencimiento, description, activo)
                }
            }
        )
    }

    couponToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { couponToDelete = null },
            title = { Text("Eliminar cupón", fontWeight = FontWeight.Bold) },
            text = {
                Text("¿Eliminar el cupón \"${target.titulo}\" (${target.codigo})? Esta acción no se puede deshacer.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCoupon(target.id)
                        couponToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_coupon_button")
                ) {
                    Text("Eliminar", color = Color(0xFFD32F2F), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { couponToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun CouponManageCard(
    coupon: Coupon,
    onToggleActive: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("coupon_card_${coupon.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (coupon.imagenUrl.isNotBlank()) {
                    AsyncImage(
                        model = coupon.imagenUrl,
                        contentDescription = "Imagen del cupón ${coupon.titulo}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF2F2F4))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFFF6600).copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = Color(0xFFFF6600))
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = coupon.titulo.ifBlank { "Sin título" },
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color(0xFF111111),
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFFF6600).copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = coupon.descuento,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFF6600)
                            )
                        }
                    }

                    Text(
                        text = "Código: ${coupon.codigo}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.DarkGray
                    )

                    if (coupon.description.isNotBlank()) {
                        Text(
                            text = coupon.description,
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }

                    if (coupon.fechaVencimiento.isNotBlank()) {
                        Text(
                            text = "Vigencia: ${coupon.fechaVencimiento}",
                            fontSize = 11.sp,
                            color = Color.Gray
                        )
                    }
                }
            }

            HorizontalDivider(color = Color.LightGray.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Switch(
                        checked = coupon.activo,
                        onCheckedChange = onToggleActive,
                        colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF4CAF50)),
                        modifier = Modifier.testTag("coupon_switch_${coupon.id}")
                    )
                    Text(
                        text = if (coupon.activo) "Activo" else "Inactivo",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (coupon.activo) Color(0xFF2E7D32) else Color.Gray
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_coupon_${coupon.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar cupón", tint = Color(0xFF111111))
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_coupon_${coupon.id}")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar cupón", tint = Color(0xFFD32F2F))
                    }
                }
            }
        }
    }
}
