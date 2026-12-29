package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.PreferencesRepository
import com.example.core.UserSettings
import com.example.data.firestore.Cart3rFirestoreRepository
import com.example.data.model.CompleteTradePlan
import com.example.data.model.Exchange
import com.example.data.model.JournalEntryDoc
import com.example.data.model.PriceAlertDoc
import com.example.data.model.SavedAnalysisDoc
import com.example.data.model.Timeframe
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

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

class WorkspaceViewModel(
    private val firestoreRepository: Cart3rFirestoreRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val settings: StateFlow<UserSettings> = preferencesRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UserSettings()
    )

    val analysesState: StateFlow<DataUiState<List<SavedAnalysisDoc>>> =
        firestoreRepository.observeAnalyses()
            .map<List<SavedAnalysisDoc>, DataUiState<List<SavedAnalysisDoc>>> {
                DataUiState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(DataUiState.Error((firestoreError ?: error).message ?: "Failed to load history."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = DataUiState.Loading
            )

    val journalState: StateFlow<DataUiState<List<JournalEntryDoc>>> =
        firestoreRepository.observeJournal()
            .map<List<JournalEntryDoc>, DataUiState<List<JournalEntryDoc>>> {
                DataUiState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(DataUiState.Error((firestoreError ?: error).message ?: "Failed to load journal."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = DataUiState.Loading
            )

    val alertsState: StateFlow<DataUiState<List<PriceAlertDoc>>> =
        firestoreRepository.observeAlerts()
            .map<List<PriceAlertDoc>, DataUiState<List<PriceAlertDoc>>> {
                DataUiState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(DataUiState.Error((firestoreError ?: error).message ?: "Failed to load alerts."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = DataUiState.Loading
            )

    fun clearToast() {
        _toastMessage.value = null
    }

    fun saveAnalysis(plan: CompleteTradePlan) {
        viewModelScope.launch {
            firestoreRepository.saveAnalysis(plan)
                .onSuccess { _toastMessage.value = "Saved ${plan.symbol} (${plan.signal.label}) to History" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to save analysis" }
        }
    }

    fun deleteAnalysis(analysisId: String) {
        viewModelScope.launch {
            firestoreRepository.deleteAnalysis(analysisId)
                .onSuccess { _toastMessage.value = "Analysis removed" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun saveJournalEntry(entry: JournalEntryDoc) {
        viewModelScope.launch {
            firestoreRepository.saveJournalEntry(entry)
                .onSuccess { _toastMessage.value = "Logged ${entry.symbol} in Trading Journal" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to log trade" }
        }
    }

    fun updateJournalOutcome(
        entryId: String,
        status: String,
        exitPrice: Double?,
        pnlUsd: Double?,
        rMultiple: Double?,
        notes: String
    ) {
        viewModelScope.launch {
            firestoreRepository.updateJournalOutcome(entryId, status, exitPrice, pnlUsd, rMultiple, notes)
                .onSuccess { _toastMessage.value = "Updated trade status to $status" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun deleteJournalEntry(entryId: String) {
        viewModelScope.launch {
            firestoreRepository.deleteJournalEntry(entryId)
                .onSuccess { _toastMessage.value = "Journal entry deleted" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun saveAlert(alert: PriceAlertDoc) {
        viewModelScope.launch {
            firestoreRepository.saveAlert(alert)
                .onSuccess { _toastMessage.value = "Alert pinned for ${alert.symbol}" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to save alert" }
        }
    }

    fun toggleAlert(alertId: String, active: Boolean) {
        viewModelScope.launch {
            firestoreRepository.toggleAlert(alertId, active)
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Failed to toggle alert" }
        }
    }

    fun deleteAlert(alertId: String) {
        viewModelScope.launch {
            firestoreRepository.deleteAlert(alertId)
                .onSuccess { _toastMessage.value = "Alert deleted" }
                .onFailure { _toastMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun updateDefaultExchange(exchange: Exchange) {
        viewModelScope.launch { preferencesRepository.updateExchange(exchange) }
    }

    fun updateDefaultTimeframe(timeframe: Timeframe) {
        viewModelScope.launch { preferencesRepository.updateTimeframe(timeframe) }
    }

    fun updateAccountBalance(balance: Double) {
        viewModelScope.launch { preferencesRepository.updateAccountBalance(balance) }
    }

    fun updateRiskPercent(risk: Double) {
        viewModelScope.launch { preferencesRepository.updateRiskPercent(risk) }
    }

    fun updateUseWebSocket(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.updateUseWebSocket(enabled) }
    }
}
