package com.developerssays.deviceai

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.genai.common.DownloadCallback
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.imagedescription.ImageDescription
import com.google.mlkit.genai.imagedescription.ImageDescriptionRequest
import com.google.mlkit.genai.imagedescription.ImageDescriberOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ImageDescriptionViewModel(application: Application) : AndroidViewModel(application) {
    private val _description = MutableStateFlow("")
    val description: StateFlow<String> = _description

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _selectedImage = MutableStateFlow<Bitmap?>(null)
    val selectedImage: StateFlow<Bitmap?> = _selectedImage

    // Accumulated text for streaming response
    private var accumulatedText = ""

    private val options = ImageDescriberOptions.builder(application).build()
    private val imageDescriber = ImageDescription.getClient(options)

    fun setSelectedImage(bitmap: Bitmap?) {
        val safeBitmap = bitmap?.takeIf { !it.isRecycled }?.let { originalBitmap ->
            try {
                // Deep copy of the bitmap to prevent recycling issues
                originalBitmap.copy(originalBitmap.config ?: Bitmap.Config.ARGB_8888, false)
            } catch (e: Exception) {
                println("Bitmap copy failed: ${e.message}")
                null
            }
        }

        _selectedImage.value = safeBitmap
        _description.value = ""
        _error.value = null
    }


    fun describeImage(bitmap: Bitmap) {
        _isLoading.value = true
        // Check if bitmap is recycled before processing
        if (bitmap.isRecycled) {
            _error.value = "Image is no longer available. Please select a new image."
            return
        }
        _error.value = null
        _description.value = ""
        accumulatedText = ""

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val deferred = async {
                    imageDescriber.checkFeatureStatus().get()
                }
                val featureStatus = deferred.await()

                when (featureStatus) {
                    FeatureStatus.DOWNLOADABLE -> {
                        imageDescriber.downloadFeature(object : DownloadCallback {
                            override fun onDownloadStarted(bytesToDownload: Long) {
                                println("Image description download started: $bytesToDownload bytes")
                            }

                            override fun onDownloadFailed(e: GenAiException) {
                                viewModelScope.launch {
                                    _isLoading.value = false
                                    _error.value = "Download failed: ${e.message}"
                                }
                            }

                            override fun onDownloadProgress(totalBytesDownloaded: Long) {
                                println("Image description download progress: $totalBytesDownloaded bytes")
                            }

                            override fun onDownloadCompleted() {
                                println("Image description download completed")
                                startImageDescriptionRequest(bitmap)
                            }
                        })
                    }
                    FeatureStatus.DOWNLOADING -> {
                        startImageDescriptionRequest(bitmap)
                    }
                    FeatureStatus.AVAILABLE -> {
                        startImageDescriptionRequest(bitmap)
                    }
                    else -> {
                        startImageDescriptionRequest(bitmap)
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

    private fun startImageDescriptionRequest(bitmap: Bitmap) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Create task request
                val imageDescriptionRequest = ImageDescriptionRequest
                    .builder(bitmap)
                    .build()

                // Run inference with a streaming callback
               /* imageDescriber.runInference(imageDescriptionRequest) { outputText ->
                    accumulatedText += outputText
                    viewModelScope.launch {
                        _description.value = accumulatedText
                        println("Image description result: $accumulatedText")
                    }
                }*/

                val response = imageDescriber.runInference(imageDescriptionRequest).get().description
                _description.value = response
                _isLoading.value = false

            } catch (e: Exception) {
                viewModelScope.launch {
                    _isLoading.value = false
                    _error.value = "Image description failed: ${e.message}"
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        imageDescriber.close()
    }
}
