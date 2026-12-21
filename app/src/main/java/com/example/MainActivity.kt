package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.ui.WorkshopScreen
import com.example.ui.WorkshopViewModel
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ManualOrderScreen
import com.example.ui.screens.OrderDetailScreen
import com.example.ui.screens.OrderListScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val viewModel: WorkshopViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        try {
            if (com.google.firebase.FirebaseApp.getApps(this).isEmpty()) {
                com.google.firebase.FirebaseApp.initializeApp(this)
            }
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "FirebaseApp init exception: ${e.message}")
        }

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val currentScreen by viewModel.currentScreen.collectAsState()
                    val orders by viewModel.orders.collectAsState()
                    val selectedOrder by viewModel.selectedOrder.collectAsState()
                    val searchQuery by viewModel.searchQuery.collectAsState()
                    val statusFilter by viewModel.statusFilter.collectAsState()
                    val workshopWhatsapp by viewModel.workshopWhatsapp.collectAsState()
                    val workshopName by viewModel.workshopName.collectAsState()
                    val workshopSignature by viewModel.workshopSignature.collectAsState()

                    // Handle system back button
                    BackHandler(enabled = currentScreen != WorkshopScreen.DASHBOARD) {
                        when (currentScreen) {
                            WorkshopScreen.ORDER_LIST, WorkshopScreen.MANUAL_ORDER, WorkshopScreen.SETTINGS -> viewModel.setScreen(WorkshopScreen.DASHBOARD)
                            WorkshopScreen.ORDER_DETAIL -> viewModel.setScreen(WorkshopScreen.ORDER_LIST)
                            else -> viewModel.setScreen(WorkshopScreen.DASHBOARD)
                        }
                    }

                    when (currentScreen) {
                        WorkshopScreen.DASHBOARD -> DashboardScreen(
                            orders = orders,
                            onNavigate = { viewModel.setScreen(it) },
                            onFilterSelect = { viewModel.setStatusFilter(it) },
                            onGenerateCouponCode = { viewModel.generateRandomCouponCode() },
                            onSaveCoupon = { code, title, discount, img ->
                                viewModel.saveCoupon(code, title, discount, img)
                            }
                        )
                        WorkshopScreen.ORDER_LIST -> OrderListScreen(
                            orders = orders,
                            searchQuery = searchQuery,
                            statusFilter = statusFilter,
                            onSearchChange = { viewModel.setSearchQuery(it) },
                            onFilterChange = { viewModel.setStatusFilter(it) },
                            onSelectOrder = { viewModel.selectOrder(it) },
                            onNavigate = { viewModel.setScreen(it) }
                        )
                        WorkshopScreen.ORDER_DETAIL -> {
                            selectedOrder?.let { order ->
                                OrderDetailScreen(
                                    order = order,
                                    workshopName = workshopName,
                                    workshopSignature = workshopSignature,
                                    onSave = { status, diag, quote, notes ->
                                        viewModel.updateOrderStatusAndDetails(order.id, status, diag, quote, notes)
                                    },
                                    onNavigate = { viewModel.setScreen(it) }
                                )
                            } ?: DashboardScreen(
                                orders = orders,
                                onNavigate = { viewModel.setScreen(it) },
                                onFilterSelect = { viewModel.setStatusFilter(it) },
                                onGenerateCouponCode = { viewModel.generateRandomCouponCode() },
                                onSaveCoupon = { code, title, discount, img ->
                                    viewModel.saveCoupon(code, title, discount, img)
                                }
                            )
                        }
                        WorkshopScreen.MANUAL_ORDER -> ManualOrderScreen(
                            onSaveOrder = { name, phone, vehicle, cat, fault ->
                                viewModel.createManualOrder(name, phone, vehicle, cat, fault)
                            },
                            onNavigate = { viewModel.setScreen(it) }
                        )
                        WorkshopScreen.SETTINGS -> SettingsScreen(
                            currentWhatsapp = workshopWhatsapp,
                            currentName = workshopName,
                            currentSignature = workshopSignature,
                            onSaveSettings = { w, n, s ->
                                viewModel.saveWorkshopSettings(w, n, s)
                            },
                            onNavigate = { viewModel.setScreen(it) }
                        )
                    }
                }
            }
        }
    }
}
