package com.example.ui.components

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.DetectedLanguage
import com.example.data.LanguageDetector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class TtsHelper(context: Context) : TextToSpeech.OnInitListener {

  private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
  private var isInitialized = false
  private val mainHandler = Handler(Looper.getMainLooper())
  private var onUtteranceDoneCallback: (() -> Unit)? = null

  private val _isPlayingId = MutableStateFlow<String?>(null)
  val isPlayingId: StateFlow<String?> = _isPlayingId.asStateFlow()

  private val _activeTtsLocaleTag = MutableStateFlow("en-US")
  val activeTtsLocaleTag: StateFlow<String> = _activeTtsLocaleTag.asStateFlow()

  override fun onInit(status: Int) {
    if (status == TextToSpeech.SUCCESS) {
      isInitialized = true
      tts?.language = Locale.US
    } else {
      Log.e("TtsHelper", "Failed to initialize TTS")
    }
  }

  fun speak(
    messageId: String,
    text: String,
    detectedLanguage: DetectedLanguage? = null,
    toggleIfSame: Boolean = true,
    onDone: (() -> Unit)? = null
  ) {
    if (!isInitialized || tts == null) {
      onDone?.invoke()
      return
    }

    if (toggleIfSame && _isPlayingId.value == messageId) {
      stop()
      onDone?.invoke()
      return
    }

    // Strip image prompt tags or markdown symbols for cleaner speech
    val speechText = text
      .replace(Regex("""\[IMAGE_PROMPT:.*?\]"""), "Image prompt generated.")
      .replace(Regex("""[*#_`>~]"""), "")
      .trim()

    if (speechText.isEmpty()) {
      onDone?.invoke()
      return
    }

    val languageToUse = detectedLanguage ?: LanguageDetector.detect(speechText)
    applyTtsLanguage(languageToUse)

    onUtteranceDoneCallback = onDone
    _isPlayingId.value = messageId

    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
      override fun onStart(utteranceId: String?) {}
      override fun onDone(utteranceId: String?) {
        mainHandler.post {
          _isPlayingId.value = null
          val cb = onUtteranceDoneCallback
          onUtteranceDoneCallback = null
          cb?.invoke()
        }
      }

      @Deprecated("Deprecated in Java")
      override fun onError(utteranceId: String?) {
        mainHandler.post {
          _isPlayingId.value = null
          val cb = onUtteranceDoneCallback
          onUtteranceDoneCallback = null
          cb?.invoke()
        }
      }

      override fun onError(utteranceId: String?, errorCode: Int) {
        mainHandler.post {
          _isPlayingId.value = null
          val cb = onUtteranceDoneCallback
          onUtteranceDoneCallback = null
          cb?.invoke()
        }
      }
    })

    val result = tts?.speak(speechText, TextToSpeech.QUEUE_FLUSH, null, messageId)
    if (result == TextToSpeech.ERROR) {
      mainHandler.post {
        _isPlayingId.value = null
        val cb = onUtteranceDoneCallback
        onUtteranceDoneCallback = null
        cb?.invoke()
      }
    }
  }

  private fun applyTtsLanguage(detected: DetectedLanguage) {
    val engine = tts ?: return
    val candidateTags = when {
      detected.isBengaliFamily -> listOf("bn-IN", "bn-BD", "hi-IN", "en-IN", "en-US")
      detected.isHindiFamily -> listOf("hi-IN", "en-IN", "en-US")
      else -> listOf("en-US", "en-GB", "en-IN")
    }

    // Always try the exact detected language locale first
    for (tag in candidateTags) {
      val locale = Locale.forLanguageTag(tag)
      val availability = engine.isLanguageAvailable(locale)
      if (availability >= TextToSpeech.LANG_AVAILABLE) {
        engine.language = locale
        _activeTtsLocaleTag.value = tag
        Log.d("TtsHelper", "TTS language set to $tag for detected ${detected.displayLabel}")
        return
      }
    }

    // Fallback: still attempt setting primary tag directly
    val primaryLocale = Locale.forLanguageTag(detected.ttsLocaleTag)
    engine.language = primaryLocale
    _activeTtsLocaleTag.value = detected.ttsLocaleTag
  }

  fun stop() {
    onUtteranceDoneCallback = null
    tts?.stop()
    _isPlayingId.value = null
  }

  fun shutdown() {
    onUtteranceDoneCallback = null
    tts?.stop()
    tts?.shutdown()
    tts = null
  }
}
