package com.developerssays.deviceai

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.genai.common.DownloadCallback
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.proofreading.Proofreading
import com.google.mlkit.genai.proofreading.ProofreadingRequest
import com.google.mlkit.genai.proofreading.ProofreadingResult
import com.google.mlkit.genai.proofreading.ProofreaderOptions
import com.google.mlkit.genai.proofreading.ProofreadingSuggestion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ProofreadingCorrection(
    val originalText: String,
    val correctedText: List<ProofreadingSuggestion>,
    val startIndex: Int = 0,
    val endIndex: Int = 0,
    val suggestions: List<String> = emptyList(),
    val confidence: Float = 0.9f // Default confidence since ML Kit doesn't provide this
)

sealed class ProofreadingState {
    object Idle : ProofreadingState()
    object Loading : ProofreadingState()
    data class Success(val corrections: List<ProofreadingCorrection>, val hasCorrections: Boolean) : ProofreadingState()
    data class Error(val message: String) : ProofreadingState()
}

class ProofreadingViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow<ProofreadingState>(ProofreadingState.Idle)
    val state: StateFlow<ProofreadingState> = _state

    // Use private mutable flows internally to avoid casting issues
    private val _corrections = MutableStateFlow<List<ProofreadingCorrection>>(emptyList())
    val corrections: StateFlow<List<ProofreadingCorrection>> get() = _corrections

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> get() = _isLoading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> get() = _error

    private val proofreaderOptions = ProofreaderOptions.builder(application)
        .setInputType(ProofreaderOptions.InputType.KEYBOARD)
        .setLanguage(ProofreaderOptions.Language.ENGLISH)
        .build()

    private val proofreader = Proofreading.getClient(proofreaderOptions)

    fun proofreadText(text: String) {
        if (text.isBlank()) return

        _state.value = ProofreadingState.Loading
        _isLoading.value = true
        _error.value = null
        _corrections.value = emptyList()

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val deferred = async {
                    proofreader.checkFeatureStatus().get()
                }
                val featureStatus = deferred.await()
                when (featureStatus) {
                    FeatureStatus.DOWNLOADABLE -> {
                        downloadFeatureAndProofread(text)
                    }
                    FeatureStatus.DOWNLOADING -> {
                        _state.value = ProofreadingState.Error("Model is currently downloading. Please try again in a moment.")
                        _isLoading.value = false
                        _error.value = "Model is downloading. Please try again."
                    }
                    FeatureStatus.AVAILABLE -> {
                        executeProofreadingRequest(text)
                    }
                    else -> {
                        _state.value = ProofreadingState.Error("Proofreading feature is not available")
                        _isLoading.value = false
                        _error.value = "Proofreading feature is not available"
                    }
                }
            } catch (e: Exception) {
                handleError("Failed to check feature status: ${e.message}")
            }
        }
    }

    private fun downloadFeatureAndProofread(text: String) {
        proofreader.downloadFeature(object : DownloadCallback {
            override fun onDownloadStarted(bytesToDownload: Long) {
                println("Proofreading download started: $bytesToDownload bytes")
            }

            override fun onDownloadFailed(e: GenAiException) {
                handleError("Download failed: ${e.message}")
            }

            override fun onDownloadProgress(totalBytesDownloaded: Long) {
                println("Proofreading download progress: $totalBytesDownloaded bytes")
            }

            override fun onDownloadCompleted() {
                println("Proofreading download completed")
                viewModelScope.launch(Dispatchers.IO) {
                    executeProofreadingRequest(text)
                }
            }
        })
    }

    private suspend fun executeProofreadingRequest(text: String) {
        try {
            val proofreadingRequest = ProofreadingRequest.builder(text).build()


            val response = proofreader.runInference(proofreadingRequest).get()


            val corrections = processProofreadingResponse(text, response)

            _state.value = ProofreadingState.Success(corrections, corrections.isNotEmpty())
            _corrections.value = corrections
            _isLoading.value = false

            println("Proofreading completed: ${corrections.size} corrections found")

        } catch (e: Exception) {
            handleError("Proofreading failed: ${e.message}")
        }
    }

    private fun processProofreadingResponse(originalText: String, response: ProofreadingResult): List<ProofreadingCorrection> {
        val corrections = mutableListOf<ProofreadingCorrection>()

        // Get the corrected text from the response
        val correctedText = response.results

        corrections.add(
            ProofreadingCorrection(
                originalText = originalText,
                correctedText = correctedText,
                startIndex = 0,
                endIndex = originalText.length,
                suggestions = listOf(correctedText.toString()), // The corrected text as a suggestion
                confidence = 0.9f // Default confidence since ML Kit doesn't provide this
            )
        )

        return corrections
    }

    private fun handleError(message: String) {
        viewModelScope.launch {
            _state.value = ProofreadingState.Error(message)
            _isLoading.value = false
            _error.value = message
        }
    }

    fun clearState() {
        _state.value = ProofreadingState.Idle
        _isLoading.value = false
        _error.value = null
        _corrections.value = emptyList()
    }

    override fun onCleared() {
        super.onCleared()
        proofreader.close()
    }
}
