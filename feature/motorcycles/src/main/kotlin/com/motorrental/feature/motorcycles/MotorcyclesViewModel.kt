package com.motorrental.feature.motorcycles

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.motorrental.core.common.AppResult
import com.motorrental.domain.model.Motorcycle
import com.motorrental.domain.model.MotorcycleStatus
import com.motorrental.domain.model.Rental
import com.motorrental.domain.usecase.ChangeMotorcycleStatusUseCase
import com.motorrental.domain.usecase.CreateMotorcycleBatchUseCase
import com.motorrental.domain.usecase.CreateMotorcycleUseCase
import com.motorrental.domain.usecase.DeactivateMotorcycleUseCase
import com.motorrental.domain.usecase.ObserveMotorcycleDetailUseCase
import com.motorrental.domain.usecase.ObserveMotorcyclesUseCase
import com.motorrental.domain.usecase.UpdateMotorcycleUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MotorcyclesUiState(
    val motorcycles: List<Motorcycle> = emptyList(),
    val searchQuery: String = "",
    val statusFilter: MotorcycleStatus? = null,
    val showInactive: Boolean = false,
    val isSubmitting: Boolean = false,
) {
    val filtered: List<Motorcycle>
        get() {
            val q = searchQuery.trim().lowercase()
            return motorcycles.filter { moto ->
                val activeMatch = showInactive || moto.isActive
                val statusMatch = statusFilter == null || moto.status == statusFilter
                val queryMatch = q.isBlank() ||
                    moto.reference.lowercase().contains(q) ||
                    moto.colorName.lowercase().contains(q) ||
                    (moto.plate?.lowercase()?.contains(q) == true) ||
                    (moto.brand?.lowercase()?.contains(q) == true) ||
                    (moto.model?.lowercase()?.contains(q) == true)
                activeMatch && statusMatch && queryMatch
            }
        }
}

sealed interface MotorcycleMessage {
    data class Info(val text: String) : MotorcycleMessage
    data class Error(val text: String) : MotorcycleMessage
}

@HiltViewModel
class MotorcyclesViewModel @Inject constructor(
    observeMotorcyclesUseCase: ObserveMotorcyclesUseCase,
    private val createMotorcycleUseCase: CreateMotorcycleUseCase,
    private val createMotorcycleBatchUseCase: CreateMotorcycleBatchUseCase,
    private val updateMotorcycleUseCase: UpdateMotorcycleUseCase,
    private val changeMotorcycleStatusUseCase: ChangeMotorcycleStatusUseCase,
    private val deactivateMotorcycleUseCase: DeactivateMotorcycleUseCase,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val statusFilter = MutableStateFlow<MotorcycleStatus?>(null)
    private val showInactive = MutableStateFlow(false)
    private val isSubmitting = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<MotorcycleMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<MotorcycleMessage> = _messages.asSharedFlow()

    val uiState: StateFlow<MotorcyclesUiState> = combine(
        observeMotorcyclesUseCase(includeInactive = true),
        searchQuery,
        statusFilter,
        showInactive,
        isSubmitting,
    ) { list, query, status, inactive, submitting ->
        MotorcyclesUiState(
            motorcycles = list,
            searchQuery = query,
            statusFilter = status,
            showInactive = inactive,
            isSubmitting = submitting,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MotorcyclesUiState(),
    )

    fun updateSearch(query: String) {
        searchQuery.value = query
    }

    fun selectStatusFilter(status: MotorcycleStatus?) {
        statusFilter.value = status
    }

    fun toggleShowInactive() {
        showInactive.value = !showInactive.value
    }

    fun createMotorcycle(
        reference: String,
        colorName: String,
        colorHex: Long,
        brand: String?,
        model: String?,
        plate: String?,
        imageUri: String?,
        status: MotorcycleStatus,
        onSuccess: () -> Unit,
    ) {
        if (isSubmitting.value) return
        viewModelScope.launch {
            isSubmitting.value = true
            try {
                when (
                    val result = createMotorcycleUseCase(
                        reference = reference,
                        colorName = colorName,
                        colorHex = colorHex,
                        brand = brand,
                        model = model,
                        plate = plate,
                        imageUri = imageUri,
                        status = status,
                        sortOrder = uiState.value.motorcycles.size,
                    )
                ) {
                    is AppResult.Success -> {
                        _messages.tryEmit(MotorcycleMessage.Info("Moto registrada: ${result.data.reference}"))
                        onSuccess()
                    }
                    is AppResult.Error -> _messages.tryEmit(MotorcycleMessage.Error(result.error.message))
                }
            } finally {
                isSubmitting.value = false
            }
        }
    }

    fun createBatch(
        prefix: String,
        count: Int,
        startNumber: Int,
        colorName: String,
        colorHex: Long,
        onSuccess: () -> Unit,
    ) {
        if (isSubmitting.value) return
        viewModelScope.launch {
            isSubmitting.value = true
            try {
                when (
                    val result = createMotorcycleBatchUseCase(
                        prefix = prefix,
                        count = count,
                        startNumber = startNumber,
                        colorName = colorName,
                        colorHex = colorHex,
                        existingCount = uiState.value.motorcycles.size,
                    )
                ) {
                    is AppResult.Success -> {
                        _messages.tryEmit(MotorcycleMessage.Info("${result.data} motocicletas agregadas."))
                        onSuccess()
                    }
                    is AppResult.Error -> _messages.tryEmit(MotorcycleMessage.Error(result.error.message))
                }
            } finally {
                isSubmitting.value = false
            }
        }
    }

    fun updateMotorcycle(
        id: String,
        reference: String,
        colorName: String,
        colorHex: Long,
        brand: String?,
        model: String?,
        plate: String?,
        imageUri: String?,
        onSuccess: () -> Unit,
    ) {
        if (isSubmitting.value) return
        viewModelScope.launch {
            isSubmitting.value = true
            try {
                when (
                    val result = updateMotorcycleUseCase(
                        id = id,
                        reference = reference,
                        colorName = colorName,
                        colorHex = colorHex,
                        brand = brand,
                        model = model,
                        plate = plate,
                        imageUri = imageUri,
                    )
                ) {
                    is AppResult.Success -> {
                        _messages.tryEmit(MotorcycleMessage.Info("Cambios guardados."))
                        onSuccess()
                    }
                    is AppResult.Error -> _messages.tryEmit(MotorcycleMessage.Error(result.error.message))
                }
            } finally {
                isSubmitting.value = false
            }
        }
    }

    fun changeStatus(id: String, newStatus: MotorcycleStatus) {
        viewModelScope.launch {
            when (val result = changeMotorcycleStatusUseCase(id, newStatus)) {
                is AppResult.Success -> _messages.tryEmit(MotorcycleMessage.Info("Estado actualizado."))
                is AppResult.Error -> _messages.tryEmit(MotorcycleMessage.Error(result.error.message))
            }
        }
    }

    fun deactivate(id: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            when (val result = deactivateMotorcycleUseCase(id)) {
                is AppResult.Success -> {
                    _messages.tryEmit(MotorcycleMessage.Info("Motocicleta desactivada (historial conservado)."))
                    onSuccess()
                }
                is AppResult.Error -> _messages.tryEmit(MotorcycleMessage.Error(result.error.message))
            }
        }
    }
}

data class MotorcycleDetailUiState(
    val motorcycle: Motorcycle? = null,
    val history: List<Rental> = emptyList(),
    val activeRental: Rental? = null,
    val isSubmitting: Boolean = false,
)

@HiltViewModel
class MotorcycleDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeMotorcycleDetailUseCase: ObserveMotorcycleDetailUseCase,
    private val updateMotorcycleUseCase: UpdateMotorcycleUseCase,
    private val changeMotorcycleStatusUseCase: ChangeMotorcycleStatusUseCase,
    private val deactivateMotorcycleUseCase: DeactivateMotorcycleUseCase,
) : ViewModel() {

    private val motorcycleId: String = checkNotNull(savedStateHandle["motorcycleId"])
    private val isSubmitting = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<MotorcycleMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<MotorcycleMessage> = _messages.asSharedFlow()

    val uiState: StateFlow<MotorcycleDetailUiState> = combine(
        observeMotorcycleDetailUseCase.observeMotorcycle(motorcycleId),
        observeMotorcycleDetailUseCase.observeHistory(motorcycleId),
        isSubmitting,
    ) { moto, rentals, submitting ->
        MotorcycleDetailUiState(
            motorcycle = moto,
            history = rentals.filter { it.isFinished },
            activeRental = rentals.firstOrNull { !it.isFinished },
            isSubmitting = submitting,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MotorcycleDetailUiState(),
    )

    fun changeStatus(newStatus: MotorcycleStatus) {
        viewModelScope.launch {
            when (val result = changeMotorcycleStatusUseCase(motorcycleId, newStatus)) {
                is AppResult.Success -> _messages.tryEmit(MotorcycleMessage.Info("Estado actualizado."))
                is AppResult.Error -> _messages.tryEmit(MotorcycleMessage.Error(result.error.message))
            }
        }
    }

    fun update(
        reference: String,
        colorName: String,
        colorHex: Long,
        brand: String?,
        model: String?,
        plate: String?,
        imageUri: String?,
        onSuccess: () -> Unit,
    ) {
        if (isSubmitting.value) return
        viewModelScope.launch {
            isSubmitting.value = true
            try {
                when (
                    val result = updateMotorcycleUseCase(
                        id = motorcycleId,
                        reference = reference,
                        colorName = colorName,
                        colorHex = colorHex,
                        brand = brand,
                        model = model,
                        plate = plate,
                        imageUri = imageUri,
                    )
                ) {
                    is AppResult.Success -> {
                        _messages.tryEmit(MotorcycleMessage.Info("Motocicleta actualizada."))
                        onSuccess()
                    }
                    is AppResult.Error -> _messages.tryEmit(MotorcycleMessage.Error(result.error.message))
                }
            } finally {
                isSubmitting.value = false
            }
        }
    }

    fun deactivate(onSuccess: () -> Unit) {
        viewModelScope.launch {
            when (val result = deactivateMotorcycleUseCase(motorcycleId)) {
                is AppResult.Success -> {
                    _messages.tryEmit(MotorcycleMessage.Info("Motocicleta desactivada."))
                    onSuccess()
                }
                is AppResult.Error -> _messages.tryEmit(MotorcycleMessage.Error(result.error.message))
            }
        }
    }
}
