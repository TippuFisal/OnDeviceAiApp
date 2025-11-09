package com.developerssays.deviceai

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.genai.common.DownloadCallback
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.summarization.Summarization
import com.google.mlkit.genai.summarization.SummarizationRequest
import com.google.mlkit.genai.summarization.SummarizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SummarizerViewModel(application: Application) : AndroidViewModel(application) {
    private val _summary = MutableStateFlow("")
    val summary: StateFlow<String> = _summary
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error


    // Replace with actual SummarizerOptions and Summarizer initialization
    private val summarizerOptions = SummarizerOptions.builder(application)
        .setInputType(SummarizerOptions.InputType.CONVERSATION)
        .setOutputType(SummarizerOptions.OutputType.TWO_BULLETS)
        .setLanguage(SummarizerOptions.Language.ENGLISH)
        .build()
    private val summarizer = Summarization.getClient(summarizerOptions)

    fun summarize(text: String) {
        _isLoading.value = true
        _error.value = null
        _summary.value = "" // Clear previous summary
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val deferred = async {
                    summarizer.checkFeatureStatus().get()
                }
                val data = deferred.await()
                if (data == FeatureStatus.DOWNLOADABLE) {
                    summarizer.downloadFeature(object : DownloadCallback {
                        override fun onDownloadStarted(bytesToDownload: Long) {
                            println("Check for onDownloadStarted -- " + bytesToDownload)
                        }
                        override fun onDownloadFailed(e: GenAiException) {
                            _isLoading.value = false
                            _error.value = e.message
                            println("Check for onDownloadFailed -- " + e)
                        }
                        override fun onDownloadProgress(totalBytesDownloaded: Long) {
                            println("Check for onDownloadProgress -- " + totalBytesDownloaded)
                        }
                        override fun onDownloadCompleted() {
                            println("Check for onDownloadCompleted")
                            startSummarization(text)
                        }
                    })
                } else if (data == FeatureStatus.DOWNLOADING) {
                    println("Check for summarize DOWNLOADING")
                    startSummarization(text)
                } else if (data == FeatureStatus.AVAILABLE) {
                    println("Check for summarize AVAILABLE")
                    startSummarization(text)
                } else {
                    println("Check for summarize startSummarization")
                    startSummarization(text)
                }
            } catch (e: Exception) {
                _isLoading.value = false
                _error.value = e.message
            }
        }
    }

    private fun startSummarization(text: String) {
        val request = SummarizationRequest.builder(text).build()
//        summarizer.runInference(request) { newText ->
//            viewModelScope.launch {
//                tempText += newText
//                _summary.value = tempText
//                println("Check for summarize Result: $tempText")
//            }
//        }

        val res = summarizer.runInference(request).get().summary
        _summary.value = res
        _isLoading.value = false
    }

    override fun onCleared() {
        super.onCleared()
        summarizer.close()
    }
}
