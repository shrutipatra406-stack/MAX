package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.data.DetectedLanguage
import com.example.data.LanguageDetector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VoiceState {
  IDLE,
  LISTENING,
  PROCESSING,
  SPEAKING,
  UNAVAILABLE
}

class VoiceAssistantHelper(
  context: Context,
  private val onFinalTranscript: (transcript: String, detectedLanguage: DetectedLanguage) -> Unit
) {

  private val appContext = context.applicationContext
  private val mainHandler = Handler(Looper.getMainLooper())
  private var speechRecognizer: SpeechRecognizer? = null

  private val _isLiveMode = MutableStateFlow(false)
  val isLiveMode: StateFlow<Boolean> = _isLiveMode.asStateFlow()

  private val _voiceState = MutableStateFlow(VoiceState.IDLE)
  val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

  private val _partialTranscript = MutableStateFlow("")
  val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

  private val _voiceStatusMessage = MutableStateFlow<String?>(null)
  val voiceStatusMessage: StateFlow<String?> = _voiceStatusMessage.asStateFlow()

  private var lastRecognizerLocaleHint: String? = null
  private var isCurrentlyListening = false

  fun isRecognitionAvailable(): Boolean {
    return SpeechRecognizer.isRecognitionAvailable(appContext)
  }

  fun startLiveMode() {
    mainHandler.post {
      if (!isRecognitionAvailable()) {
        _isLiveMode.value = false
        _voiceState.value = VoiceState.UNAVAILABLE
        _voiceStatusMessage.value = "Speech recognition service unavailable on this device."
        return@post
      }
      _voiceStatusMessage.value = null
      _isLiveMode.value = true
      startListeningInternal()
    }
  }

  fun stopLiveMode() {
    mainHandler.post {
      _isLiveMode.value = false
      _partialTranscript.value = ""
      _voiceState.value = VoiceState.IDLE
      isCurrentlyListening = false
      mainHandler.removeCallbacksAndMessages(null)
      try {
        speechRecognizer?.stopListening()
        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
      } catch (e: Exception) {
        Log.w(TAG, "Error stopping SpeechRecognizer", e)
      }
      speechRecognizer = null
    }
  }

  fun pauseForAiResponse() {
    mainHandler.post {
      isCurrentlyListening = false
      if (_isLiveMode.value) {
        _voiceState.value = VoiceState.PROCESSING
      }
      try {
        speechRecognizer?.cancel()
      } catch (_: Exception) {
      }
    }
  }

  fun onAiSpeakingStarted() {
    mainHandler.post {
      if (_isLiveMode.value) {
        _voiceState.value = VoiceState.SPEAKING
      }
    }
  }

  fun resumeListeningAfterTts() {
    mainHandler.post {
      if (_isLiveMode.value) {
        scheduleRestartListening(delayMs = 300L)
      }
    }
  }

  private fun scheduleRestartListening(delayMs: Long = 350L) {
    mainHandler.removeCallbacks(restartRunnable)
    if (_isLiveMode.value) {
      mainHandler.postDelayed(restartRunnable, delayMs)
    }
  }

  private val restartRunnable = Runnable {
    if (_isLiveMode.value && !isCurrentlyListening) {
      startListeningInternal()
    }
  }

  private fun startListeningInternal() {
    if (!_isLiveMode.value) return

    try {
      if (speechRecognizer == null) {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
          setRecognitionListener(createListener())
        }
      }

      lastRecognizerLocaleHint = null
      _partialTranscript.value = ""
      _voiceState.value = VoiceState.LISTENING
      isCurrentlyListening = true

      val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)

        // Enable native auto language detection on Android 14+ (API 34+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
          putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true)
          putStringArrayListExtra(
            RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES,
            arrayListOf("en-US", "bn-IN", "bn-BD", "hi-IN")
          )
        } else {
          // On older Android versions, en-IN / auto accepts English + Romanized Bengali/Hindi cleanly
          putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
        }
      }

      speechRecognizer?.startListening(intent)
    } catch (e: Exception) {
      Log.e(TAG, "Failed to start SpeechRecognizer", e)
      isCurrentlyListening = false
      scheduleRestartListening(800L)
    }
  }

  private fun createListener(): RecognitionListener = object : RecognitionListener {
    override fun onReadyForSpeech(params: Bundle?) {
      if (_isLiveMode.value) {
        _voiceState.value = VoiceState.LISTENING
      }
    }

    override fun onBeginningOfSpeech() {}

    override fun onRmsChanged(rmsdB: Float) {}

    override fun onBufferReceived(buffer: ByteArray?) {}

    override fun onEndOfSpeech() {
      isCurrentlyListening = false
    }

    override fun onLanguageDetection(results: Bundle) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        val detected = results.getString(SpeechRecognizer.DETECTED_LANGUAGE)
        if (!detected.isNullOrBlank()) {
          lastRecognizerLocaleHint = detected
          Log.d(TAG, "SpeechRecognizer detected language: $detected")
        }
      }
    }

    override fun onPartialResults(partialResults: Bundle?) {
      val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
      val text = matches?.firstOrNull()?.trim() ?: ""
      if (text.isNotEmpty()) {
        _partialTranscript.value = text
      }
    }

    override fun onResults(results: Bundle?) {
      isCurrentlyListening = false
      val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
      val bestMatch = matches?.firstOrNull()?.trim() ?: ""
      _partialTranscript.value = ""

      if (bestMatch.isNotEmpty()) {
        val detected = LanguageDetector.detect(bestMatch, lastRecognizerLocaleHint)
        if (_isLiveMode.value) {
          _voiceState.value = VoiceState.PROCESSING
        }
        onFinalTranscript(bestMatch, detected)
      } else if (_isLiveMode.value) {
        scheduleRestartListening(300L)
      }
    }

    override fun onError(error: Int) {
      isCurrentlyListening = false
      _partialTranscript.value = ""
      if (!_isLiveMode.value) {
        _voiceState.value = VoiceState.IDLE
        return
      }

      when (error) {
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
          // Normal silence in live continuous mode: keep listening!
          scheduleRestartListening(250L)
        }
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
          // Recreate recognizer cleanly
          try {
            speechRecognizer?.destroy()
          } catch (_: Exception) {
          }
          speechRecognizer = null
          scheduleRestartListening(500L)
        }
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
          _isLiveMode.value = false
          _voiceState.value = VoiceState.IDLE
          _voiceStatusMessage.value = "Microphone permission is required for Live Voice mode."
        }
        else -> {
          Log.w(TAG, "SpeechRecognizer transient error code: $error")
          scheduleRestartListening(700L)
        }
      }
    }

    override fun onEvent(eventType: Int, params: Bundle?) {}
  }

  fun shutdown() {
    stopLiveMode()
  }

  companion object {
    private const val TAG = "VoiceAssistantHelper"
  }
}
