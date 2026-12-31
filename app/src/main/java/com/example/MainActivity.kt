package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import com.example.ui.screens.ClientProfileScreen
import com.example.ui.screens.ClientsScreen
import com.example.ui.screens.CouponsScreen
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
    val previousScreen by viewModel.previousScreen.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val couponsState by viewModel.couponsState.collectAsStateWithLifecycle()
    val clientsState by viewModel.clientsState.collectAsStateWithLifecycle()
    val selectedOrder by viewModel.selectedOrder.collectAsStateWithLifecycle()
    val selectedClient by viewModel.selectedClient.collectAsStateWithLifecycle()
    val selectedClientRegistered by viewModel.selectedClientRegistered.collectAsStateWithLifecycle()
    val manualOrderPrefill by viewModel.manualOrderPrefill.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val clientSearchQuery by viewModel.clientSearchQuery.collectAsStateWithLifecycle()
    val statusFilter by viewModel.statusFilter.collectAsStateWithLifecycle()
    val workshopWhatsapp by viewModel.workshopWhatsapp.collectAsStateWithLifecycle()
    val workshopName by viewModel.workshopName.collectAsStateWithLifecycle()
    val workshopSignature by viewModel.workshopSignature.collectAsStateWithLifecycle()
    val operationMessage by viewModel.operationMessage.collectAsStateWithLifecycle()

    LaunchedEffect(operationMessage) {
        operationMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            viewModel.clearOperationMessage()
        }
    }

    val orders = (ordersState as? UiState.Success)?.data.orEmpty()
    val ordersError = (ordersState as? UiState.Error)?.message
    val coupons = (couponsState as? UiState.Success)?.data.orEmpty()
    val couponsError = (couponsState as? UiState.Error)?.message
    val clients = (clientsState as? UiState.Success)?.data.orEmpty()
    val clientsError = (clientsState as? UiState.Error)?.message

    val performSignOut: () -> Unit = {
        signOut(
            credentialManager = credentialManager,
            scope = scope,
            onBeforeSignOut = {
                viewModel.selectOrder(null)
                viewModel.selectClient(null)
                viewModel.setScreen(WorkshopScreen.DASHBOARD)
            },
            onSignOutComplete = onSignedOut
        )
    }

    BackHandler(enabled = currentScreen != WorkshopScreen.DASHBOARD) {
        when (currentScreen) {
            WorkshopScreen.ORDER_LIST,
            WorkshopScreen.COUPONS,
            WorkshopScreen.CLIENTS,
            WorkshopScreen.SETTINGS -> viewModel.setScreen(WorkshopScreen.DASHBOARD)
            WorkshopScreen.CLIENT_PROFILE -> viewModel.setScreen(WorkshopScreen.CLIENTS)
            WorkshopScreen.ORDER_DETAIL -> viewModel.setScreen(
                if (previousScreen == WorkshopScreen.CLIENT_PROFILE) WorkshopScreen.CLIENT_PROFILE
                else WorkshopScreen.ORDER_LIST
            )
            WorkshopScreen.MANUAL_ORDER -> {
                viewModel.clearManualOrderPrefill()
                viewModel.setScreen(
                    if (previousScreen == WorkshopScreen.CLIENT_PROFILE) WorkshopScreen.CLIENT_PROFILE
                    else WorkshopScreen.DASHBOARD
                )
            }
            WorkshopScreen.DASHBOARD -> Unit
        }
    }

    when (currentScreen) {
        WorkshopScreen.DASHBOARD -> DashboardScreen(
            orders = orders,
            couponsCount = coupons.size,
            isLoading = ordersState is UiState.Loading,
            syncError = ordersError,
            userEmail = currentUserEmail,
            isAdmin = viewModel.isAdminUser,
            onNavigate = { viewModel.setScreen(it) },
            onFilterSelect = { viewModel.setStatusFilter(it) },
            onGenerateCouponCode = { viewModel.generateRandomCouponCode() },
            onSaveCoupon = { code, title, discount, imagenUrl, fechaVencimiento, description, activo ->
                viewModel.saveCoupon(code, title, discount, imagenUrl, fechaVencimiento, description, activo)
            },
            onSignOut = performSignOut
        )
        WorkshopScreen.ORDER_LIST -> OrderListScreen(
            orders = orders,
            searchQuery = searchQuery,
            statusFilter = statusFilter,
            onSearchChange = { viewModel.setSearchQuery(it) },
            onFilterChange = { viewModel.setStatusFilter(it) },
            onSelectOrder = { viewModel.selectOrder(it, returnTo = WorkshopScreen.ORDER_LIST) },
            onDeleteOrder = { viewModel.deleteOrder(it) },
            onNavigate = { viewModel.setScreen(it) }
        )
        WorkshopScreen.COUPONS -> CouponsScreen(
            coupons = coupons,
            isLoading = couponsState is UiState.Loading,
            syncError = couponsError,
            onNavigate = { viewModel.setScreen(it) },
            onGenerateCouponCode = { viewModel.generateRandomCouponCode() },
            onCreateCoupon = { code, title, discount, imagenUrl, fechaVencimiento, description, activo ->
                viewModel.saveCoupon(code, title, discount, imagenUrl, fechaVencimiento, description, activo)
            },
            onUpdateCoupon = { id, title, discount, imagenUrl, fechaVencimiento, description, activo ->
                viewModel.updateCoupon(id, title, discount, imagenUrl, fechaVencimiento, description, activo)
            },
            onToggleActive = { id, active -> viewModel.toggleCouponActive(id, active) },
            onDeleteCoupon = { viewModel.deleteCoupon(it) }
        )
        WorkshopScreen.CLIENTS -> ClientsScreen(
            clients = clients,
            orders = orders,
            searchQuery = clientSearchQuery,
            isLoading = clientsState is UiState.Loading,
            syncError = clientsError,
            onSearchChange = { viewModel.setClientSearchQuery(it) },
            onSelectClient = { client, isRegistered ->
                viewModel.selectClient(client, isRegistered)
            },
            onCreateClient = { name, phone, altPhone, email, notes ->
                viewModel.saveClient(name, phone, altPhone, email, notes)
            },
            onUpdateClient = { id, name, phone, altPhone, email, notes ->
                viewModel.updateClient(id, name, phone, altPhone, email, notes)
            },
            onDeleteClient = { viewModel.deleteClient(it) },
            onNavigate = { viewModel.setScreen(it) }
        )
        WorkshopScreen.CLIENT_PROFILE -> {
            selectedClient?.let { client ->
                ClientProfileScreen(
                    client = client,
                    isRegistered = selectedClientRegistered,
                    allOrders = orders,
                    onBack = { viewModel.setScreen(WorkshopScreen.CLIENTS) },
                    onCreateClient = { name, phone, altPhone, email, notes ->
                        viewModel.saveClient(name, phone, altPhone, email, notes)
                    },
                    onUpdateClient = { id, name, phone, altPhone, email, notes ->
                        viewModel.updateClient(id, name, phone, altPhone, email, notes)
                    },
                    onNewQuoteForClient = { target ->
                        viewModel.openManualOrderForClient(
                            name = target.name,
                            phone = target.phone,
                            clientId = if (selectedClientRegistered) target.id else ""
                        )
                    },
                    onSelectOrder = { order ->
                        viewModel.selectOrder(order, returnTo = WorkshopScreen.CLIENT_PROFILE)
                    },
                    onDeleteOrder = { viewModel.deleteOrder(it) }
                )
            } ?: viewModel.setScreen(WorkshopScreen.CLIENTS)
        }
        WorkshopScreen.ORDER_DETAIL -> {
            selectedOrder?.let { order ->
                OrderDetailScreen(
                    order = order,
                    workshopName = workshopName,
                    workshopSignature = workshopSignature,
                    onSave = { status, diag, quote, notes ->
                        viewModel.updateOrderStatusAndDetails(order.id, status, diag, quote, notes)
                    },
                    onDelete = { viewModel.deleteOrder(it) },
                    onBack = {
                        viewModel.setScreen(
                            if (previousScreen == WorkshopScreen.CLIENT_PROFILE) WorkshopScreen.CLIENT_PROFILE
                            else WorkshopScreen.ORDER_LIST
                        )
                    }
                )
            } ?: viewModel.setScreen(WorkshopScreen.ORDER_LIST)
        }
        WorkshopScreen.MANUAL_ORDER -> ManualOrderScreen(
            prefillName = manualOrderPrefill.name,
            prefillPhone = manualOrderPrefill.phone,
            prefillClientId = manualOrderPrefill.clientId,
            onSaveOrder = { name, phone, vehicle, cat, fault, clientId ->
                viewModel.createManualOrder(name, phone, vehicle, cat, fault, clientId)
            },
            onBack = {
                viewModel.clearManualOrderPrefill()
                viewModel.setScreen(
                    if (previousScreen == WorkshopScreen.CLIENT_PROFILE) WorkshopScreen.CLIENT_PROFILE
                    else WorkshopScreen.DASHBOARD
                )
            },
            onSaved = {
                viewModel.setScreen(
                    if (previousScreen == WorkshopScreen.CLIENT_PROFILE) WorkshopScreen.CLIENT_PROFILE
                    else WorkshopScreen.ORDER_LIST
                )
            }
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
