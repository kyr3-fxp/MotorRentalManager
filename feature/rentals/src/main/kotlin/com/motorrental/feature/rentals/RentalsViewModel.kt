package com.motorrental.feature.rentals

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.motorrental.core.common.AppResult
import com.motorrental.core.common.TimeProvider
import com.motorrental.domain.model.AppSettings
import com.motorrental.domain.model.Motorcycle
import com.motorrental.domain.model.MotorcycleStatus
import com.motorrental.domain.model.PricingBreakdown
import com.motorrental.domain.model.Rental
import com.motorrental.domain.model.ReturnSummary
import com.motorrental.domain.pricing.RentalPricingCalculator
import com.motorrental.domain.usecase.CalculateRentalPriceUseCase
import com.motorrental.domain.usecase.ConfirmReturnUseCase
import com.motorrental.domain.usecase.ObserveMotorcyclesUseCase
import com.motorrental.domain.usecase.ObserveRentalByIdUseCase
import com.motorrental.domain.usecase.ObserveSettingsUseCase
import com.motorrental.domain.usecase.PreviewReturnSummaryUseCase
import com.motorrental.domain.usecase.StartRentalUseCase
import com.motorrental.domain.usecase.StartRentalGroupUseCase
import com.motorrental.domain.usecase.ObserveRentalGroupUseCase
import com.motorrental.domain.usecase.SyncOverdueRentalsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import java.time.Instant
import javax.inject.Inject

data class StartRentalUiState(
    val availableMotorcycles: List<Motorcycle> = emptyList(),
    val selectedMotorcycleId: String? = null,
    val durationText: String = "20",
    val durationMinutes: Int = 20,
    val initialPriceCop: Long? = 10_000L,
    val validationError: String? = null,
    val now: Instant = Instant.now(),
    val isSubmitting: Boolean = false,
    val isGroupMode: Boolean = false,
    val selectedMotorcycleIds: Set<String> = emptySet(),
) {
    val selectedMotorcycle: Motorcycle?
        get() = availableMotorcycles.firstOrNull { it.id == selectedMotorcycleId }
}

sealed interface RentalNavEvent {
    data class RentalStarted(val rentalId: String) : RentalNavEvent
    data class RentalGroupStarted(val groupId: String) : RentalNavEvent
    data object RentalReturned : RentalNavEvent
    data class Error(val message: String) : RentalNavEvent
}

@HiltViewModel
class StartRentalViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeMotorcyclesUseCase: ObserveMotorcyclesUseCase,
    private val calculateRentalPriceUseCase: CalculateRentalPriceUseCase,
    private val startRentalUseCase: StartRentalUseCase,
    private val startRentalGroupUseCase: StartRentalGroupUseCase,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val preselectedId: String? = savedStateHandle["preselectedMotorcycleId"]
    private data class Selection(val singleId: String?, val groupIds: Set<String> = emptySet(), val groupMode: Boolean = false)
    private val selection = MutableStateFlow(Selection(preselectedId))
    private val durationText = MutableStateFlow("20")
    private val isSubmitting = MutableStateFlow(false)
    private val submitMutex = Mutex()

    private val _events = MutableSharedFlow<RentalNavEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<RentalNavEvent> = _events.asSharedFlow()

    private val clockFlow: Flow<Instant> = flow {
        while (true) {
            emit(timeProvider.nowInstant())
            delay(1_000L)
        }
    }

    val uiState: StateFlow<StartRentalUiState> = combine(
        observeMotorcyclesUseCase(includeInactive = false),
        selection,
        durationText,
        clockFlow,
        isSubmitting,
    ) { allMotos, selected, text, now, submitting ->
        val available = allMotos.filter { it.status == MotorcycleStatus.AVAILABLE }
        val effectiveSelected = selected.singleId?.takeIf { id -> available.any { it.id == id } }
            ?: available.firstOrNull()?.id
        val validGroupIds = selected.groupIds.intersect(available.map { it.id }.toSet())

        val parsed = text.toIntOrNull()
        val priceResult = if (parsed != null) calculateRentalPriceUseCase.initialPriceCop(parsed) else null
        val priceCop = (priceResult as? AppResult.Success)?.data
        val error = when {
            text.isBlank() -> "Ingresa la duración en minutos."
            parsed == null -> "Duración inválida."
            priceResult is AppResult.Error -> priceResult.error.message
            else -> null
        }

        StartRentalUiState(
            availableMotorcycles = available,
            selectedMotorcycleId = effectiveSelected,
            durationText = text,
            durationMinutes = parsed ?: 0,
            initialPriceCop = priceCop,
            validationError = error,
            now = now,
            isSubmitting = submitting,
            isGroupMode = selected.groupMode,
            selectedMotorcycleIds = validGroupIds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = StartRentalUiState(now = timeProvider.nowInstant()),
    )

    fun selectMotorcycle(id: String) {
        val current = selection.value
        selection.value = if (current.groupMode) current.copy(
            groupIds = if (id in current.groupIds) current.groupIds - id else current.groupIds + id,
        ) else current.copy(singleId = id)
    }

    fun toggleGroupMode() {
        val current = selection.value
        selection.value = current.copy(
            groupMode = !current.groupMode,
            groupIds = if (!current.groupMode) current.singleId?.let(::setOf) ?: emptySet() else emptySet(),
        )
    }

    fun selectPresetDuration(minutes: Int) {
        durationText.value = minutes.toString()
    }

    fun updateDurationText(raw: String) {
        if (raw.length <= 4) {
            durationText.value = raw.filter(Char::isDigit)
        }
    }

    fun incrementDuration(delta: Int) {
        val current = durationText.value.toIntOrNull() ?: RentalPricingCalculator.MIN_DURATION_MINUTES
        val next = (current + delta).coerceIn(
            RentalPricingCalculator.MIN_DURATION_MINUTES,
            RentalPricingCalculator.MAX_DURATION_MINUTES,
        )
        durationText.value = next.toString()
    }

    fun confirmStartRental() {
        val snapshot = uiState.value
        val motoId = snapshot.selectedMotorcycleId
        if (snapshot.isGroupMode && snapshot.selectedMotorcycleIds.isEmpty()) {
            _events.tryEmit(RentalNavEvent.Error("Selecciona al menos una motocicleta para el grupo."))
            return
        }
        if (!snapshot.isGroupMode && motoId.isNullOrBlank()) {
            _events.tryEmit(RentalNavEvent.Error("No hay motocicletas disponibles."))
            return
        }
        if (snapshot.validationError != null || snapshot.initialPriceCop == null) {
            _events.tryEmit(RentalNavEvent.Error(snapshot.validationError ?: "Duración inválida."))
            return
        }
        if (!submitMutex.tryLock()) return

        viewModelScope.launch {
            isSubmitting.value = true
            try {
                if (snapshot.isGroupMode) {
                    when (val result = startRentalGroupUseCase(snapshot.selectedMotorcycleIds.toList(), snapshot.durationMinutes)) {
                        is AppResult.Success -> _events.tryEmit(RentalNavEvent.RentalGroupStarted(result.data.first().groupId!!))
                        is AppResult.Error -> _events.tryEmit(RentalNavEvent.Error(result.error.message))
                    }
                } else {
                    when (val result = startRentalUseCase(motoId!!, snapshot.durationMinutes)) {
                        is AppResult.Success -> _events.tryEmit(RentalNavEvent.RentalStarted(result.data.id))
                        is AppResult.Error -> _events.tryEmit(RentalNavEvent.Error(result.error.message))
                    }
                }
            } finally {
                isSubmitting.value = false
                submitMutex.unlock()
            }
        }
    }
}

data class RentalGroupUiState(
    val rentals: List<Rental> = emptyList(),
    val now: Instant = Instant.now(),
    val pendingReturnSummary: ReturnSummary? = null,
    val isSubmitting: Boolean = false,
)

@HiltViewModel
class RentalGroupViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeRentalGroupUseCase: ObserveRentalGroupUseCase,
    private val previewReturnSummaryUseCase: PreviewReturnSummaryUseCase,
    private val confirmReturnUseCase: ConfirmReturnUseCase,
    private val timeProvider: TimeProvider,
) : ViewModel() {
    private val groupId: String = checkNotNull(savedStateHandle["groupId"])
    private val pending = MutableStateFlow<ReturnSummary?>(null)
    private val isSubmitting = MutableStateFlow(false)
    private val clockFlow = flow {
        while (true) { emit(timeProvider.nowInstant()); delay(1_000L) }
    }
    val uiState: StateFlow<RentalGroupUiState> = combine(
        observeRentalGroupUseCase(groupId), clockFlow, pending, isSubmitting,
    ) { rentals, now, summary, submitting ->
        RentalGroupUiState(rentals, now, summary, submitting)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), RentalGroupUiState())

    fun requestReturn(rentalId: String) = viewModelScope.launch {
        when (val result = previewReturnSummaryUseCase(rentalId, timeProvider.nowInstant())) {
            is AppResult.Success -> pending.value = result.data
            is AppResult.Error -> Unit
        }
    }
    fun dismissReturn() { pending.value = null }
    fun confirmReturn(pricing: PricingBreakdown) = viewModelScope.launch {
        val summary = pending.value ?: return@launch
        isSubmitting.value = true
        try {
            when (confirmReturnUseCase(summary.rental.id, summary.returnedAt, pricing)) {
                is AppResult.Success -> pending.value = null
                is AppResult.Error -> Unit
            }
        } finally { isSubmitting.value = false }
    }
}

data class ActiveRentalUiState(
    val rental: Rental? = null,
    val now: Instant = Instant.now(),
    val settings: AppSettings = AppSettings(),
    val liveBreakdown: PricingBreakdown? = null,
    val pendingReturnSummary: ReturnSummary? = null,
    val isSubmitting: Boolean = false,
)

@HiltViewModel
class ActiveRentalViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeRentalByIdUseCase: ObserveRentalByIdUseCase,
    observeSettingsUseCase: ObserveSettingsUseCase,
    private val calculateRentalPriceUseCase: CalculateRentalPriceUseCase,
    private val previewReturnSummaryUseCase: PreviewReturnSummaryUseCase,
    private val confirmReturnUseCase: ConfirmReturnUseCase,
    private val syncOverdueRentalsUseCase: SyncOverdueRentalsUseCase,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val rentalId: String = checkNotNull(savedStateHandle["rentalId"])
    private val pendingSummary = MutableStateFlow<ReturnSummary?>(null)
    private val isSubmitting = MutableStateFlow(false)
    private val returnMutex = Mutex()
    private var syncedOverdue = false

    private val _events = MutableSharedFlow<RentalNavEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<RentalNavEvent> = _events.asSharedFlow()

    private val clockFlow: Flow<Instant> = flow {
        while (true) {
            emit(timeProvider.nowInstant())
            delay(1_000L)
        }
    }

    val uiState: StateFlow<ActiveRentalUiState> = combine(
        observeRentalByIdUseCase(rentalId),
        observeSettingsUseCase(),
        clockFlow,
        pendingSummary,
        isSubmitting,
    ) { rental, settings, now, pending, submitting ->
        val breakdown = rental?.let { r ->
            if (!r.isFinished && !now.isBefore(r.plannedEndAt) && !syncedOverdue) {
                syncedOverdue = true
                viewModelScope.launch { syncOverdueRentalsUseCase(now) }
            }
            if (!r.isFinished) {
                calculateRentalPriceUseCase.calculateLiveBreakdown(
                    rental = r,
                    now = now,
                    policy = settings.roundingPolicy,
                    gracePeriodMinutes = settings.gracePeriodMinutes,
                )
            } else {
                null
            }
        }
        ActiveRentalUiState(
            rental = rental,
            now = now,
            settings = settings,
            liveBreakdown = breakdown,
            pendingReturnSummary = pending,
            isSubmitting = submitting,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ActiveRentalUiState(now = timeProvider.nowInstant()),
    )

    fun requestReturnPreview() {
        if (isSubmitting.value) return
        viewModelScope.launch {
            val capturedAt = timeProvider.nowInstant()
            when (val result = previewReturnSummaryUseCase(rentalId, capturedAt)) {
                is AppResult.Success -> pendingSummary.value = result.data
                is AppResult.Error -> _events.tryEmit(RentalNavEvent.Error(result.error.message))
            }
        }
    }

    fun dismissReturnPreview() {
        if (!isSubmitting.value) {
            pendingSummary.value = null
        }
    }

    fun confirmReturn(pricing: PricingBreakdown? = null) {
        val summary = pendingSummary.value ?: return
        if (!returnMutex.tryLock()) return

        viewModelScope.launch {
            isSubmitting.value = true
            try {
                when (val result = confirmReturnUseCase(rentalId, summary.returnedAt, pricing)) {
                    is AppResult.Success -> {
                        pendingSummary.value = null
                        _events.tryEmit(RentalNavEvent.RentalReturned)
                    }
                    is AppResult.Error -> _events.tryEmit(RentalNavEvent.Error(result.error.message))
                }
            } finally {
                isSubmitting.value = false
                returnMutex.unlock()
            }
        }
    }
}
