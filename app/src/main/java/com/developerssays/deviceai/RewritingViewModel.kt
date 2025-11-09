package com.developerssays.deviceai

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.genai.common.DownloadCallback
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.rewriting.Rewriting
import com.google.mlkit.genai.rewriting.RewritingRequest
import com.google.mlkit.genai.rewriting.RewriterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class RewritingResult(
    val originalText: String,
    val rewrittenText: String,
    val outputType: Int, // Keep as Int to match RewriterOptions.OutputType constants
    val confidence: Float = 0f
)

class RewritingViewModel(application: Application) : AndroidViewModel(application) {
    private val _results = MutableStateFlow<List<RewritingResult>>(emptyList())
    val results: StateFlow<List<RewritingResult>> = _results

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    // Fixed: Change StateFlow type to Int to match the actual value type
    private val _selectedOutputType = MutableStateFlow(RewriterOptions.OutputType.ELABORATE)
    val selectedOutputType: StateFlow<Int> = _selectedOutputType

    private var rewriter: com.google.mlkit.genai.rewriting.Rewriter? = null

    fun setOutputType(outputType: Int) {
        _selectedOutputType.value = outputType
    }

    fun rewriteText(text: String, outputType: Int) {
        _isLoading.value = true
        _error.value = null
        _results.value = emptyList()

        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Create new rewriter with selected output type
                val rewriterOptions = RewriterOptions.builder(getApplication())
                    .setOutputType(outputType)
                    .setLanguage(RewriterOptions.Language.ENGLISH)
                    .build()

                rewriter?.close() // Close previous instance
                rewriter = Rewriting.getClient(rewriterOptions)

                val deferred = async {
                    rewriter!!.checkFeatureStatus().get()
                }
                val featureStatus = deferred.await()

                when (featureStatus) {
                    FeatureStatus.DOWNLOADABLE -> {
                        rewriter!!.downloadFeature(object : DownloadCallback {
                            override fun onDownloadStarted(bytesToDownload: Long) {
                                println("Rewriting download started: $bytesToDownload bytes")
                            }

                            override fun onDownloadFailed(e: GenAiException) {
                                viewModelScope.launch {
                                    _isLoading.value = false
                                    _error.value = "Download failed: ${e.message}"
                                }
                            }

                            override fun onDownloadProgress(totalBytesDownloaded: Long) {
                                println("Rewriting download progress: $totalBytesDownloaded bytes")
                            }

                            override fun onDownloadCompleted() {
                                println("Rewriting download completed")
                                startRewritingRequest(text, outputType)
                            }
                        })
                    }
                    FeatureStatus.DOWNLOADING -> {
                        startRewritingRequest(text, outputType)
                    }
                    FeatureStatus.AVAILABLE -> {
                        startRewritingRequest(text, outputType)
                    }
                    else -> {
                        startRewritingRequest(text, outputType)
                    }
                }
            } catch (e: Exception) {
                viewModelScope.launch {
                    _isLoading.value = false
                    _error.value = e.message
                }
            }
        }
    }

    private fun startRewritingRequest(text: String, outputType: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val rewritingRequest = RewritingRequest.builder(text).build()
                val deferred = async {
                    rewriter!!.runInference(rewritingRequest).get()
                }
                val response = deferred.await()

                val results = mutableListOf<RewritingResult>()

                // Fixed: Process the results correctly
                response.results.forEach { result ->
                    results.add(
                        RewritingResult(
                            originalText = text,
                            rewrittenText = result.text,
                            outputType = outputType,
                            confidence = result.zza() // Fixed: Extract confidence properly
                        )
                    )
                }

                viewModelScope.launch {
                    _results.value = results
                    _isLoading.value = false
                    println("Rewriting results: ${results.size} variations generated")
                }

            } catch (e: Exception) {
                viewModelScope.launch {
                    _isLoading.value = false
                    _error.value = "Rewriting failed: ${e.message}"
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        rewriter?.close()
    }
}