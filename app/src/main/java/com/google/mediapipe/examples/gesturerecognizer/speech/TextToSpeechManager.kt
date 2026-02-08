/*
 * TextToSpeechManager.kt
 * Handles Text-to-Speech functionality for gesture vocalization
 */
package com.google.mediapipe.examples.gesturerecognizer.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale

/**
 * Manages Text-to-Speech functionality for converting recognized gestures to speech.
 * Implements cooldown mechanism to prevent repeated vocalization of the same gesture.
 */
class TextToSpeechManager(
    context: Context,
    private val onInitialized: ((Boolean) -> Unit)? = null
) : TextToSpeech.OnInitListener {

    companion object {
        private const val TAG = "TextToSpeechManager"
        private const val DEFAULT_COOLDOWN_MS = 2000L // 2 seconds cooldown
        private const val MIN_CONFIDENCE_THRESHOLD = 0.7f
    }

    private var textToSpeech: TextToSpeech? = null
    private var isInitialized = false
    private var isSpeaking = false

    // Cooldown mechanism
    private var lastSpokenGesture: String? = null
    private var lastSpokenTime: Long = 0
    private var cooldownDurationMs: Long = DEFAULT_COOLDOWN_MS

    // Speech settings
    private var speechRate: Float = 1.0f
    private var pitch: Float = 1.0f
    private var currentLocale: Locale = Locale.US

    // Listener for speech events
    private var speechListener: SpeechListener? = null

    init {
        textToSpeech = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = textToSpeech?.setLanguage(currentLocale)
            isInitialized = result != TextToSpeech.LANG_MISSING_DATA &&
                           result != TextToSpeech.LANG_NOT_SUPPORTED

            if (isInitialized) {
                textToSpeech?.setSpeechRate(speechRate)
                textToSpeech?.setPitch(pitch)
                setupUtteranceListener()
                Log.d(TAG, "TextToSpeech initialized successfully")
            } else {
                Log.e(TAG, "Language not supported: $currentLocale")
            }
        } else {
            isInitialized = false
            Log.e(TAG, "TextToSpeech initialization failed with status: $status")
        }
        onInitialized?.invoke(isInitialized)
    }

    private fun setupUtteranceListener() {
        textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                isSpeaking = true
                speechListener?.onSpeechStarted(utteranceId)
            }

            override fun onDone(utteranceId: String?) {
                isSpeaking = false
                speechListener?.onSpeechCompleted(utteranceId)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                isSpeaking = false
                speechListener?.onSpeechError(utteranceId, "Unknown error")
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                isSpeaking = false
                speechListener?.onSpeechError(utteranceId, "Error code: $errorCode")
            }
        })
    }

    /**
     * Speaks the given gesture text if cooldown has elapsed and confidence is sufficient.
     * @param gestureName The name of the recognized gesture
     * @param confidence The confidence level of the recognition (0.0 to 1.0)
     * @return true if speech was initiated, false otherwise
     */
    fun speakGesture(gestureName: String, confidence: Float): Boolean {
        if (!isInitialized) {
            Log.w(TAG, "TextToSpeech not initialized")
            return false
        }

        if (confidence < MIN_CONFIDENCE_THRESHOLD) {
            Log.d(TAG, "Confidence $confidence below threshold $MIN_CONFIDENCE_THRESHOLD")
            return false
        }

        // Check cooldown
        val currentTime = System.currentTimeMillis()
        if (gestureName == lastSpokenGesture &&
            (currentTime - lastSpokenTime) < cooldownDurationMs) {
            Log.d(TAG, "Cooldown active for gesture: $gestureName")
            return false
        }

        // Don't speak if already speaking
        if (isSpeaking) {
            Log.d(TAG, "Already speaking, skipping: $gestureName")
            return false
        }

        // Get the text to speak (mapped from gesture name)
        val textToSpeak = GestureToTextMapper.getSpokenText(gestureName)

        // Speak the gesture
        val utteranceId = "gesture_${System.currentTimeMillis()}"
        val result = textToSpeech?.speak(
            textToSpeak,
            TextToSpeech.QUEUE_FLUSH,
            null,
            utteranceId
        )

        if (result == TextToSpeech.SUCCESS) {
            lastSpokenGesture = gestureName
            lastSpokenTime = currentTime
            Log.d(TAG, "Speaking gesture: $gestureName -> $textToSpeak")
            return true
        }

        return false
    }

    /**
     * Speaks arbitrary text immediately
     */
    fun speak(text: String): Boolean {
        if (!isInitialized) return false

        val utteranceId = "text_${System.currentTimeMillis()}"
        return textToSpeech?.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            utteranceId
        ) == TextToSpeech.SUCCESS
    }

    /**
     * Stops any ongoing speech
     */
    fun stop() {
        textToSpeech?.stop()
        isSpeaking = false
    }

    /**
     * Sets the cooldown duration between repeated gesture announcements
     */
    fun setCooldownDuration(durationMs: Long) {
        cooldownDurationMs = durationMs
    }

    /**
     * Sets the speech rate (0.5 = half speed, 1.0 = normal, 2.0 = double speed)
     */
    fun setSpeechRate(rate: Float) {
        speechRate = rate.coerceIn(0.1f, 3.0f)
        textToSpeech?.setSpeechRate(speechRate)
    }

    /**
     * Sets the pitch (0.5 = low, 1.0 = normal, 2.0 = high)
     */
    fun setPitch(pitchValue: Float) {
        pitch = pitchValue.coerceIn(0.5f, 2.0f)
        textToSpeech?.setPitch(pitch)
    }

    /**
     * Sets the language for speech output
     */
    fun setLanguage(locale: Locale): Boolean {
        currentLocale = locale
        val result = textToSpeech?.setLanguage(locale)
        return result != TextToSpeech.LANG_MISSING_DATA &&
               result != TextToSpeech.LANG_NOT_SUPPORTED
    }

    /**
     * Checks if the TTS engine is available and working
     */
    fun isAvailable(): Boolean = isInitialized

    /**
     * Checks if currently speaking
     */
    fun isSpeaking(): Boolean = isSpeaking

    /**
     * Resets the cooldown, allowing immediate speech of any gesture
     */
    fun resetCooldown() {
        lastSpokenGesture = null
        lastSpokenTime = 0
    }

    /**
     * Sets a listener for speech events
     */
    fun setSpeechListener(listener: SpeechListener?) {
        speechListener = listener
    }

    /**
     * Releases TTS resources. Call this when done using the manager.
     */
    fun shutdown() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        isInitialized = false
    }

    /**
     * Listener interface for speech events
     */
    interface SpeechListener {
        fun onSpeechStarted(utteranceId: String?)
        fun onSpeechCompleted(utteranceId: String?)
        fun onSpeechError(utteranceId: String?, error: String)
    }
}

