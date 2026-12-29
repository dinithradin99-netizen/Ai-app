package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.Cart3rAiRepository
import com.example.data.model.CompleteTradePlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "AiAnalyzerViewModel"

sealed interface AiAnalysisState {
    data object Idle : AiAnalysisState
    data object Loading : AiAnalysisState
    data class StreamingNarrative(val text: String) : AiAnalysisState
    data class Success(val plan: CompleteTradePlan, val narrative: String? = null) : AiAnalysisState
    data class Error(val message: String) : AiAnalysisState
}

data class AiAnalyzerUiState(
    val selectedImageUri: Uri? = null,
    val selectedBitmap: Bitmap? = null,
    val symbolHint: String = "",
    val timeframeHint: String = "",
    val userNotes: String = "",
    val analysisState: AiAnalysisState = AiAnalysisState.Idle,
    val liveBriefingState: AiAnalysisState = AiAnalysisState.Idle
)

class AiAnalyzerViewModel(
    private val aiRepository: Cart3rAiRepository = Cart3rAiRepository()
) : ViewModel() {

    private val _state = MutableStateFlow(AiAnalyzerUiState())
    val state: StateFlow<AiAnalyzerUiState> = _state.asStateFlow()

    fun updateSymbolHint(value: String) {
        _state.update { it.copy(symbolHint = value.uppercase().take(16)) }
    }

    fun updateTimeframeHint(value: String) {
        _state.update { it.copy(timeframeHint = value.take(10)) }
    }

    fun updateNotes(value: String) {
        _state.update { it.copy(userNotes = value.take(400)) }
    }

    fun clearSelection() {
        _state.update {
            it.copy(
                selectedImageUri = null,
                selectedBitmap = null,
                analysisState = AiAnalysisState.Idle
            )
        }
    }

    fun onImageSelected(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val bitmap = decodeScaledBitmap(context, uri, maxDim = 1440)
                if (bitmap != null) {
                    _state.update {
                        it.copy(
                            selectedImageUri = uri,
                            selectedBitmap = bitmap,
                            analysisState = AiAnalysisState.Idle
                        )
                    }
                } else {
                    _state.update {
                        it.copy(analysisState = AiAnalysisState.Error("Could not decode the selected chart image."))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image decode failed", e)
                _state.update {
                    it.copy(analysisState = AiAnalysisState.Error(e.localizedMessage ?: "Image loading failed."))
                }
            }
        }
    }

    fun analyzeScreenshot() {
        val snap = _state.value
        val bitmap = snap.selectedBitmap ?: run {
            _state.update {
                it.copy(analysisState = AiAnalysisState.Error("Please upload a chart screenshot first."))
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(analysisState = AiAnalysisState.Loading) }
            try {
                val plan = aiRepository.analyzeChartScreenshot(
                    bitmap = bitmap,
                    symbolHint = snap.symbolHint,
                    timeframeHint = snap.timeframeHint,
                    userNotes = snap.userNotes
                )
                _state.update { it.copy(analysisState = AiAnalysisState.Success(plan)) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI screenshot analysis timed out", e)
                _state.update {
                    it.copy(analysisState = AiAnalysisState.Error("Analysis timed out. Please retry with a clearer image."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI screenshot analysis failed", e)
                _state.update {
                    it.copy(analysisState = AiAnalysisState.Error(e.localizedMessage ?: "Gemini analysis failed."))
                }
            }
        }
    }

    fun synthesizeLivePlan(plan: CompleteTradePlan) {
        viewModelScope.launch {
            _state.update { it.copy(liveBriefingState = AiAnalysisState.Loading) }
            try {
                val text = aiRepository.synthesizeLiveAnalysis(plan) { partial ->
                    _state.update { it.copy(liveBriefingState = AiAnalysisState.StreamingNarrative(partial)) }
                }
                if (text.isNotBlank()) {
                    _state.update { it.copy(liveBriefingState = AiAnalysisState.Success(plan, text)) }
                } else {
                    _state.update { it.copy(liveBriefingState = AiAnalysisState.Error("AI returned an empty briefing.")) }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI live synthesis timed out", e)
                _state.update {
                    it.copy(liveBriefingState = AiAnalysisState.Error("AI briefing timed out. Try again."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI live synthesis failed", e)
                _state.update {
                    it.copy(liveBriefingState = AiAnalysisState.Error(e.localizedMessage ?: "AI briefing failed."))
                }
            }
        }
    }

    private suspend fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? =
        withContext(Dispatchers.IO) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }
}
