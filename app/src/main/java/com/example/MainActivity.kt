package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.WorkshopPreferences
import com.example.data.WorkshopRepository
import com.example.ui.UiState
import com.example.ui.WorkshopScreen
import com.example.ui.WorkshopViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ManualOrderScreen
import com.example.ui.screens.OrderDetailScreen
import com.example.ui.screens.OrderListScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppContent()
                }
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            WorkshopApp(
                currentUserId = user.uid,
                currentUserEmail = user.email,
                isEmailVerified = user.isEmailVerified,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun WorkshopApp(
    currentUserId: String,
    currentUserEmail: String?,
    isEmailVerified: Boolean,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: WorkshopViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                WorkshopViewModel(
                    repository = WorkshopRepository(context.applicationContext),
                    preferences = WorkshopPreferences(context.applicationContext),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    isEmailVerified = isEmailVerified
                )
            }
        }
    )

    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val couponsState by viewModel.couponsState.collectAsStateWithLifecycle()
    val selectedOrder by viewModel.selectedOrder.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val statusFilter by viewModel.statusFilter.collectAsStateWithLifecycle()
    val workshopWhatsapp by viewModel.workshopWhatsapp.collectAsStateWithLifecycle()
    val workshopName by viewModel.workshopName.collectAsStateWithLifecycle()
    val workshopSignature by viewModel.workshopSignature.collectAsStateWithLifecycle()

    val orders = (ordersState as? UiState.Success)?.data.orEmpty()
    val ordersError = (ordersState as? UiState.Error)?.message
    val couponsCount = (couponsState as? UiState.Success)?.data?.size ?: 0
    val isOrdersLoading = ordersState is UiState.Loading

    val performSignOut: () -> Unit = {
        signOut(
            credentialManager = credentialManager,
            scope = scope,
            onBeforeSignOut = {
                viewModel.selectOrder(null)
                viewModel.setScreen(WorkshopScreen.DASHBOARD)
            },
            onSignOutComplete = onSignedOut
        )
    }

    BackHandler(enabled = currentScreen != WorkshopScreen.DASHBOARD) {
        when (currentScreen) {
            WorkshopScreen.ORDER_LIST, WorkshopScreen.MANUAL_ORDER, WorkshopScreen.SETTINGS ->
                viewModel.setScreen(WorkshopScreen.DASHBOARD)
            WorkshopScreen.ORDER_DETAIL ->
                viewModel.setScreen(WorkshopScreen.ORDER_LIST)
            else ->
                viewModel.setScreen(WorkshopScreen.DASHBOARD)
        }
    }

    when (currentScreen) {
        WorkshopScreen.DASHBOARD -> DashboardScreen(
            orders = orders,
            couponsCount = couponsCount,
            isLoading = isOrdersLoading,
            syncError = ordersError,
            userEmail = currentUserEmail,
            isAdmin = viewModel.isAdminUser,
            onNavigate = { viewModel.setScreen(it) },
            onFilterSelect = { viewModel.setStatusFilter(it) },
            onGenerateCouponCode = { viewModel.generateRandomCouponCode() },
            onSaveCoupon = { code, title, discount, imagenUrl, fechaVencimiento ->
                viewModel.saveCoupon(code, title, discount, imagenUrl, fechaVencimiento)
            },
            onSignOut = performSignOut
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
                couponsCount = couponsCount,
                isLoading = isOrdersLoading,
                syncError = ordersError,
                userEmail = currentUserEmail,
                isAdmin = viewModel.isAdminUser,
                onNavigate = { viewModel.setScreen(it) },
                onFilterSelect = { viewModel.setStatusFilter(it) },
                onGenerateCouponCode = { viewModel.generateRandomCouponCode() },
                onSaveCoupon = { code, title, discount, imagenUrl, fechaVencimiento ->
                    viewModel.saveCoupon(code, title, discount, imagenUrl, fechaVencimiento)
                },
                onSignOut = performSignOut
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
            userEmail = currentUserEmail,
            isAdmin = viewModel.isAdminUser,
            onSaveSettings = { w, n, s ->
                viewModel.saveWorkshopSettings(w, n, s)
            },
            onSignOut = performSignOut,
            onNavigate = { viewModel.setScreen(it) }
        )
    }
}
