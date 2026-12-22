package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.AdminConfig
import com.example.data.WorkshopPreferences
import com.example.data.WorkshopRepository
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

    private val _selectedOrder = MutableStateFlow<ServiceOrder?>(null)
    val selectedOrder: StateFlow<ServiceOrder?> = _selectedOrder.asStateFlow()

    private val _currentScreen = MutableStateFlow(WorkshopScreen.DASHBOARD)
    val currentScreen: StateFlow<WorkshopScreen> = _currentScreen.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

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

    fun generateRandomCouponCode(): String {
        val allowedChars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return (1..8).map { allowedChars.random() }.joinToString("")
    }

    suspend fun saveCoupon(
        codigo: String,
        titulo: String,
        descuento: String,
        imagenUrl: String,
        fechaVencimiento: String = ""
    ) {
        val couponId = "CPN_" + System.currentTimeMillis()
        repository.saveCoupon(
            couponId = couponId,
            codigo = codigo,
            titulo = titulo,
            descuento = descuento,
            imagenUrl = imagenUrl,
            fechaVencimiento = fechaVencimiento
        ).getOrThrow()
    }

    fun setScreen(screen: WorkshopScreen) {
        _currentScreen.value = screen
    }

    fun selectOrder(order: ServiceOrder?) {
        _selectedOrder.value = order
        if (order != null) {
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

    fun createManualOrder(
        clientName: String,
        clientPhone: String,
        vehicleInfo: String,
        category: String,
        faultOrService: String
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
                faultOrService = faultOrService
            )
            result.onFailure { error ->
                _operationMessage.value = "Error al crear orden: ${error.message}"
            }
        }
    }
}

enum class WorkshopScreen {
    DASHBOARD,
    ORDER_LIST,
    ORDER_DETAIL,
    MANUAL_ORDER,
    SETTINGS
}
