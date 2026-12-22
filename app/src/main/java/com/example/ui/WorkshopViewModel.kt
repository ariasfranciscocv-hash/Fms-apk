package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.WorkshopPreferences
import com.example.data.WorkshopRepository
import com.example.model.Coupon
import com.example.model.ServiceOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WorkshopViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = WorkshopRepository(
        databaseId = application.getString(R.string.firestore_database_id)
    )
    private val preferences = WorkshopPreferences(application)

    private val _orders = MutableStateFlow<List<ServiceOrder>>(emptyList())
    val orders: StateFlow<List<ServiceOrder>> = _orders.asStateFlow()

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

    init {
        loadOrders()
    }

    fun saveWorkshopSettings(whatsapp: String, name: String, signature: String) {
        preferences.workshopWhatsapp = whatsapp
        preferences.workshopName = name
        preferences.workshopSignature = signature
        _workshopWhatsapp.value = whatsapp
        _workshopName.value = name
        _workshopSignature.value = signature
    }

    fun generateRandomCouponCode(): String {
        val allowedChars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        return (1..8).map { allowedChars.random() }.joinToString("")
    }

    suspend fun saveCoupon(codigo: String, titulo: String, descuento: String, urlImagen: String) {
        val coupon = Coupon(
            id = "CPN_" + System.currentTimeMillis(),
            codigo = codigo,
            titulo = titulo,
            descuento = descuento,
            urlImagen = urlImagen,
            activo = true,
            fechaCreacion = repository.getCurrentMexicoCityTime()
        )
        repository.saveCoupon(coupon)
    }

    fun loadOrders() {
        viewModelScope.launch {
            try {
                val fetched = repository.fetchOrders()
                _orders.value = fetched
            } catch (e: Exception) {
                // Keep existing or fallback
            }
        }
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
            try {
                val updatedList = _orders.value.map { order ->
                    if (order.id == orderId) {
                        val updated = order.copy(
                            status = newStatus,
                            diagnosis = diagnosis,
                            quoteAmount = quoteAmount,
                            internalNotes = internalNotes
                        )
                        viewModelScope.launch { repository.updateOrder(updated) }
                        updated
                    } else {
                        order
                    }
                }
                _orders.value = updatedList
                if (_selectedOrder.value?.id == orderId) {
                    _selectedOrder.value = updatedList.find { it.id == orderId }
                }
            } catch (e: Exception) {
                // handle error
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
            try {
                val prefix = if (category.contains("Diagnóstico", true)) "FMS-DX-" else "FMS-"
                val randomNum = (100000..999999).random()
                val newId = prefix + randomNum
                val newOrder = ServiceOrder(
                    id = newId,
                    clientName = clientName,
                    clientPhone = clientPhone,
                    vehicleInfo = vehicleInfo,
                    category = category,
                    faultOrService = faultOrService,
                    date = repository.getCurrentMexicoCityTime(),
                    status = "Nueva",
                    diagnosis = "",
                    quoteAmount = 0.0,
                    internalNotes = "Registro manual en taller FMS."
                )

                repository.updateOrder(newOrder)
                _orders.update { listOf(newOrder) + it }
            } catch (e: Exception) {
                // handle error
            }
        }
    }

    fun isAdmin(email: String?): Boolean {
        return email == "arias.francisco.cv@gmail.com" || email == "aenriquezcampod@gmail.com"
    }
}

enum class WorkshopScreen {
    DASHBOARD,
    ORDER_LIST,
    ORDER_DETAIL,
    MANUAL_ORDER,
    SETTINGS
}
