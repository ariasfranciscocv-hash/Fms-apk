package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.AdminConfig
import com.example.data.WorkshopPreferences
import com.example.data.WorkshopRepository
import com.example.model.Client
import com.example.model.Coupon
import com.example.model.ServiceOrder
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ClientPrefill(
    val name: String = "",
    val phone: String = "",
    val clientId: String = ""
)

class WorkshopViewModel(
    private val repository: WorkshopRepository,
    private val preferences: WorkshopPreferences,
    val currentUserId: String,
    val currentUserEmail: String?,
    val isEmailVerified: Boolean
) : ViewModel() {

    val isAdminUser: Boolean = AdminConfig.isAdmin(currentUserId, currentUserEmail, isEmailVerified)

    val ordersState: StateFlow<UiState<List<ServiceOrder>>> = repository.observeOrders()
        .map<List<ServiceOrder>, UiState<List<ServiceOrder>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Error al observar órdenes en Firestore."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val couponsState: StateFlow<UiState<List<Coupon>>> = repository.observeCoupons()
        .map<List<Coupon>, UiState<List<Coupon>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Error al observar cupones en Firestore."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val clientsState: StateFlow<UiState<List<Client>>> = repository.observeClients()
        .map<List<Client>, UiState<List<Client>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Error al observar clientes en Firestore."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _selectedOrder = MutableStateFlow<ServiceOrder?>(null)
    val selectedOrder: StateFlow<ServiceOrder?> = _selectedOrder.asStateFlow()

    private val _selectedClient = MutableStateFlow<Client?>(null)
    val selectedClient: StateFlow<Client?> = _selectedClient.asStateFlow()

    private val _selectedClientRegistered = MutableStateFlow(true)
    val selectedClientRegistered: StateFlow<Boolean> = _selectedClientRegistered.asStateFlow()

    private val _manualOrderPrefill = MutableStateFlow(ClientPrefill())
    val manualOrderPrefill: StateFlow<ClientPrefill> = _manualOrderPrefill.asStateFlow()

    private val _previousScreen = MutableStateFlow(WorkshopScreen.ORDER_LIST)
    val previousScreen: StateFlow<WorkshopScreen> = _previousScreen.asStateFlow()

    private val _currentScreen = MutableStateFlow(WorkshopScreen.DASHBOARD)
    val currentScreen: StateFlow<WorkshopScreen> = _currentScreen.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _clientSearchQuery = MutableStateFlow("")
    val clientSearchQuery: StateFlow<String> = _clientSearchQuery.asStateFlow()

    private val _statusFilter = MutableStateFlow("Todas")
    val statusFilter: StateFlow<String> = _statusFilter.asStateFlow()

    private val _workshopWhatsapp = MutableStateFlow(preferences.workshopWhatsapp)
    val workshopWhatsapp: StateFlow<String> = _workshopWhatsapp.asStateFlow()

    private val _workshopName = MutableStateFlow(preferences.workshopName)
    val workshopName: StateFlow<String> = _workshopName.asStateFlow()

    private val _workshopSignature = MutableStateFlow(preferences.workshopSignature)
    val workshopSignature: StateFlow<String> = _workshopSignature.asStateFlow()

    private val _operationMessage = MutableStateFlow<String?>(null)
    val operationMessage: StateFlow<String?> = _operationMessage.asStateFlow()

    init {
        syncConfigFromCloud()
    }

    private fun syncConfigFromCloud() {
        viewModelScope.launch {
            try {
                val result = repository.fetchWorkshopConfig()
                result.onSuccess { cloudConfig ->
                    if (cloudConfig != null) {
                        if (cloudConfig.numeroActivo.isNotBlank()) {
                            preferences.workshopWhatsapp = cloudConfig.numeroActivo
                            _workshopWhatsapp.value = cloudConfig.numeroActivo
                        }
                        if (cloudConfig.nombreTaller.isNotBlank()) {
                            preferences.workshopName = cloudConfig.nombreTaller
                            _workshopName.value = cloudConfig.nombreTaller
                        }
                        if (cloudConfig.firma.isNotBlank()) {
                            preferences.workshopSignature = cloudConfig.firma
                            _workshopSignature.value = cloudConfig.firma
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Local preferences remain active if cloud config is absent/unreachable
            }
        }
    }

    fun clearOperationMessage() {
        _operationMessage.value = null
    }

    fun saveWorkshopSettings(whatsapp: String, name: String, signature: String) {
        preferences.workshopWhatsapp = whatsapp
        preferences.workshopName = name
        preferences.workshopSignature = signature
        _workshopWhatsapp.value = whatsapp
        _workshopName.value = name
        _workshopSignature.value = signature

        if (isAdminUser) {
            viewModelScope.launch {
                val result = repository.saveWorkshopConfig(whatsapp, name, signature)
                result.onFailure { error ->
                    _operationMessage.value = "Guardado localmente. Error al sincronizar en nube: ${error.message}"
                }.onSuccess {
                    _operationMessage.value = "Configuración guardada localmente y en Firestore."
                }
            }
        }
    }

    // --- Cupones ---

    fun generateRandomCouponCode(): String {
        val allowedChars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return (1..8).map { allowedChars.random() }.joinToString("")
    }

    suspend fun saveCoupon(
        codigo: String,
        titulo: String,
        descuento: String,
        imagenUrl: String,
        fechaVencimiento: String = "",
        description: String = "",
        activo: Boolean = true
    ) {
        val couponId = "CPN_" + System.currentTimeMillis()
        repository.saveCoupon(
            couponId = couponId,
            codigo = codigo,
            titulo = titulo,
            descuento = descuento,
            imagenUrl = imagenUrl,
            fechaVencimiento = fechaVencimiento,
            description = description,
            activo = activo
        ).getOrThrow()
    }

    suspend fun updateCoupon(
        couponId: String,
        titulo: String,
        descuento: String,
        imagenUrl: String,
        fechaVencimiento: String,
        description: String,
        activo: Boolean
    ) {
        repository.updateCoupon(
            couponId = couponId,
            titulo = titulo,
            descuento = descuento,
            imagenUrl = imagenUrl,
            fechaVencimiento = fechaVencimiento,
            description = description,
            activo = activo
        ).getOrThrow()
    }

    fun toggleCouponActive(couponId: String, active: Boolean) {
        viewModelScope.launch {
            repository.toggleCouponActive(couponId, active)
                .onFailure { error ->
                    _operationMessage.value = "Error al actualizar cupón: ${error.message}"
                }
        }
    }

    fun deleteCoupon(couponId: String) {
        viewModelScope.launch {
            repository.deleteCoupon(couponId)
                .onFailure { error ->
                    _operationMessage.value = "Error al eliminar cupón: ${error.message}"
                }.onSuccess {
                    _operationMessage.value = "Cupón eliminado."
                }
        }
    }

    // --- Clientes ---

    fun selectClient(client: Client?, isRegistered: Boolean = true) {
        _selectedClient.value = client
        _selectedClientRegistered.value = isRegistered
        if (client != null) {
            _currentScreen.value = WorkshopScreen.CLIENT_PROFILE
        }
    }

    fun setClientSearchQuery(query: String) {
        _clientSearchQuery.value = query
    }

    suspend fun saveClient(
        name: String,
        phone: String,
        altPhone: String,
        email: String,
        notes: String
    ): String {
        val newId = "CLI_" + System.currentTimeMillis()
        val id = repository.saveClient(newId, name, phone, altPhone, email, notes).getOrThrow()
        if (_currentScreen.value == WorkshopScreen.CLIENT_PROFILE) {
            _selectedClient.value = Client(
                id = id,
                userId = currentUserId,
                name = name.trim(),
                phone = phone.trim(),
                altPhone = altPhone.trim(),
                email = email.trim(),
                notes = notes.trim()
            )
            _selectedClientRegistered.value = true
        }
        return id
    }

    suspend fun updateClient(
        clientId: String,
        name: String,
        phone: String,
        altPhone: String,
        email: String,
        notes: String
    ) {
        repository.updateClient(clientId, name, phone, altPhone, email, notes).getOrThrow()
        if (_selectedClient.value?.id == clientId) {
            _selectedClient.value = _selectedClient.value?.copy(
                name = name.trim(),
                phone = phone.trim(),
                altPhone = altPhone.trim(),
                email = email.trim(),
                notes = notes.trim()
            )
            _selectedClientRegistered.value = true
        }
    }

    fun deleteClient(clientId: String) {
        viewModelScope.launch {
            repository.deleteClient(clientId)
                .onFailure { error ->
                    _operationMessage.value = "Error al eliminar cliente: ${error.message}"
                }.onSuccess {
                    _operationMessage.value = "Cliente eliminado."
                    if (_selectedClient.value?.id == clientId) {
                        _selectedClient.value = null
                        if (_currentScreen.value == WorkshopScreen.CLIENT_PROFILE) {
                            _currentScreen.value = WorkshopScreen.CLIENTS
                        }
                    }
                }
        }
    }

    // --- Navegación y Órdenes ---

    fun setScreen(screen: WorkshopScreen) {
        if (screen == WorkshopScreen.MANUAL_ORDER) {
            _previousScreen.value = _currentScreen.value
        }
        _currentScreen.value = screen
    }

    fun openManualOrderForClient(name: String, phone: String, clientId: String) {
        _previousScreen.value = _currentScreen.value
        _manualOrderPrefill.value = ClientPrefill(
            name = name,
            phone = normalizeMxPhone10(phone),
            clientId = clientId
        )
        _currentScreen.value = WorkshopScreen.MANUAL_ORDER
    }

    fun clearManualOrderPrefill() {
        _manualOrderPrefill.value = ClientPrefill()
    }

    fun selectOrder(order: ServiceOrder?, returnTo: WorkshopScreen = _currentScreen.value) {
        _selectedOrder.value = order
        if (order != null) {
            _previousScreen.value = if (returnTo == WorkshopScreen.ORDER_DETAIL) {
                WorkshopScreen.ORDER_LIST
            } else {
                returnTo
            }
            _currentScreen.value = WorkshopScreen.ORDER_DETAIL
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setStatusFilter(status: String) {
        _statusFilter.value = status
    }

    fun updateOrderStatusAndDetails(
        orderId: String,
        newStatus: String,
        diagnosis: String,
        quoteAmount: Double,
        internalNotes: String
    ) {
        viewModelScope.launch {
            val result = repository.updateOrderDetails(
                orderId = orderId,
                newStatus = newStatus,
                diagnosis = diagnosis,
                quoteAmount = quoteAmount,
                internalNotes = internalNotes
            )
            result.onFailure { error ->
                _operationMessage.value = "Error al actualizar orden: ${error.message}"
            }.onSuccess {
                _selectedOrder.value = _selectedOrder.value?.let { current ->
                    if (current.id == orderId) {
                        current.copy(
                            status = newStatus,
                            diagnosis = diagnosis,
                            quoteAmount = quoteAmount,
                            internalNotes = internalNotes
                        )
                    } else current
                }
            }
        }
    }

    fun deleteOrder(orderId: String) {
        viewModelScope.launch {
            repository.deleteOrder(orderId)
                .onFailure { error ->
                    _operationMessage.value = "Error al eliminar cotización: ${error.message}"
                }.onSuccess {
                    _operationMessage.value = "Cotización eliminada."
                    if (_selectedOrder.value?.id == orderId) {
                        _selectedOrder.value = null
                    }
                }
        }
    }

    fun createManualOrder(
        clientName: String,
        clientPhone: String,
        vehicleInfo: String,
        category: String,
        faultOrService: String,
        clientId: String = ""
    ) {
        viewModelScope.launch {
            val prefix = if (category.contains("Diagnóstico", true)) "FMS-DX-" else "FMS-"
            val newId = prefix + (100000..999999).random()
            val result = repository.createOrder(
                orderId = newId,
                clientName = clientName,
                clientPhone = clientPhone,
                vehicleInfo = vehicleInfo,
                category = category,
                faultOrService = faultOrService,
                clientId = clientId
            )
            result.onFailure { error ->
                _operationMessage.value = "Error al crear orden: ${error.message}"
            }.onSuccess {
                _operationMessage.value = "Orden $newId registrada."
                clearManualOrderPrefill()
            }
        }
    }
}

fun normalizeMxPhone10(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return if (digits.length > 10) digits.takeLast(10) else digits
}

fun buildWhatsAppUrl(rawPhone: String, message: String = ""): String {
    val digits = rawPhone.filter { it.isDigit() }
    val withCountry = if (digits.length == 10) "52$digits" else digits
    return if (message.isBlank()) {
        "https://wa.me/$withCountry"
    } else {
        "https://wa.me/$withCountry?text=${android.net.Uri.encode(message)}"
    }
}

enum class WorkshopScreen {
    DASHBOARD,
    ORDER_LIST,
    COUPONS,
    CLIENTS,
    CLIENT_PROFILE,
    ORDER_DETAIL,
    MANUAL_ORDER,
    SETTINGS
}
