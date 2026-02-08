/*
 * GestureSpeechController.kt
 * Central controller coordinating gesture detection and speech I/O
 */
package com.google.mediapipe.examples.gesturerecognizer.speech

import android.content.Context
import android.util.Log
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizerResult
import java.util.Locale

/**
 * Central controller that coordinates gesture detection with speech output.
 * Implements the complete gesture-to-speech workflow with cooldown management.
 */
class GestureSpeechController(
    context: Context,
    private val listener: GestureSpeechListener? = null
) : SpeechToTextManager.VoiceCommandListener, TextToSpeechManager.SpeechListener {

    companion object {
        private const val TAG = "GestureSpeechController"
        private const val DEFAULT_COOLDOWN_MS = 2000L
        private const val MIN_CONFIDENCE = 0.7f
    }

    // Speech managers
    private val ttsManager: TextToSpeechManager
    private val sttManager: SpeechToTextManager

    // State management
    private var isDetectionActive = true
    private var isMuted = false
    private var lastSpokenText: String? = null

    // Sentence formation for future enhancement
    private val sentenceBuffer = StringBuilder()
    private var lastGestureTime = 0L
    private val sentenceTimeout = 3000L // 3 seconds gap to complete sentence

    init {
        ttsManager = TextToSpeechManager(context) { initialized ->
            if (initialized) {
                Log.d(TAG, "TTS initialized successfully")
                listener?.onTtsReady()
            } else {
                Log.e(TAG, "TTS initialization failed")
                listener?.onError("Text-to-Speech initialization failed")
            }
        }
        ttsManager.setSpeechListener(this)

        sttManager = SpeechToTextManager(context, this)
    }

    /**
     * Processes a gesture recognition result and speaks if appropriate
     */
    fun processGestureResult(result: GestureRecognizerResult) {
        if (!isDetectionActive || isMuted) return

        val gestures = result.gestures()
        if (gestures.isEmpty() || gestures[0].isEmpty()) return

        val topGesture = gestures[0][0]
        val gestureName = topGesture.categoryName()
        val confidence = topGesture.score()

        Log.d(TAG, "Gesture detected: $gestureName (confidence: $confidence)")

        // Check if this gesture should be spoken
        if (GestureToTextMapper.shouldSpeak(gestureName) && confidence >= MIN_CONFIDENCE) {
            val success = ttsManager.speakGesture(gestureName, confidence)
            if (success) {
                val spokenText = GestureToTextMapper.getSpokenText(gestureName)
                lastSpokenText = spokenText
                listener?.onGestureSpoken(gestureName, spokenText, confidence)

                // Add to sentence buffer
                updateSentenceBuffer(spokenText)
            }
        }
    }

    /**
     * Adds text to sentence buffer for sentence formation feature
     */
    private fun updateSentenceBuffer(text: String) {
        val currentTime = System.currentTimeMillis()

        // Clear buffer if too much time has passed
        if (currentTime - lastGestureTime > sentenceTimeout && sentenceBuffer.isNotEmpty()) {
            val completeSentence = sentenceBuffer.toString().trim()
            if (completeSentence.isNotEmpty()) {
                listener?.onSentenceCompleted(completeSentence)
            }
            sentenceBuffer.clear()
        }

        // Add new text
        if (sentenceBuffer.isNotEmpty()) {
            sentenceBuffer.append(" ")
        }
        sentenceBuffer.append(text)
        lastGestureTime = currentTime

        listener?.onSentenceUpdated(sentenceBuffer.toString())
    }

    /**
     * Starts voice command listening
     */
    fun startVoiceCommandListening(continuous: Boolean = false) {
        if (sttManager.hasPermission()) {
            sttManager.startListening(continuous)
        } else {
            listener?.onError("Microphone permission required for voice commands")
        }
    }

    /**
     * Stops voice command listening
     */
    fun stopVoiceCommandListening() {
        sttManager.stopListening()
    }

    /**
     * Manually speaks text
     */
    fun speak(text: String) {
        if (!isMuted) {
            ttsManager.speak(text)
        }
    }

    /**
     * Repeats the last spoken text
     */
    fun repeatLastSpoken() {
        lastSpokenText?.let { speak(it) }
    }

    /**
     * Clears the sentence buffer
     */
    fun clearSentenceBuffer() {
        sentenceBuffer.clear()
        listener?.onSentenceUpdated("")
    }

    /**
     * Gets the current sentence being formed
     */
    fun getCurrentSentence(): String = sentenceBuffer.toString()

    /**
     * Speaks the complete sentence and clears the buffer
     */
    fun speakAndClearSentence() {
        val sentence = sentenceBuffer.toString().trim()
        if (sentence.isNotEmpty()) {
            speak(sentence)
            listener?.onSentenceCompleted(sentence)
            sentenceBuffer.clear()
        }
    }

    // State control methods
    fun startDetection() {
        isDetectionActive = true
        ttsManager.resetCooldown()
        listener?.onDetectionStateChanged(true)
        speak("Detection started")
    }

    fun stopDetection() {
        isDetectionActive = false
        listener?.onDetectionStateChanged(false)
        speak("Detection stopped")
    }

    fun pauseDetection() {
        isDetectionActive = false
        listener?.onDetectionStateChanged(false)
    }

    fun resumeDetection() {
        isDetectionActive = true
        ttsManager.resetCooldown()
        listener?.onDetectionStateChanged(true)
    }

    fun mute() {
        isMuted = true
        ttsManager.stop()
        listener?.onMuteStateChanged(true)
    }

    fun unmute() {
        isMuted = false
        listener?.onMuteStateChanged(false)
    }

    fun isDetectionActive(): Boolean = isDetectionActive
    fun isMuted(): Boolean = isMuted

    // Settings methods
    fun setCooldownDuration(durationMs: Long) {
        ttsManager.setCooldownDuration(durationMs)
    }

    fun setSpeechRate(rate: Float) {
        ttsManager.setSpeechRate(rate)
    }

    fun setPitch(pitch: Float) {
        ttsManager.setPitch(pitch)
    }

    fun setLanguage(locale: Locale) {
        ttsManager.setLanguage(locale)
        sttManager.setLanguage(locale)
    }

    fun addCustomGestureMapping(gestureName: String, spokenText: String) {
        GestureToTextMapper.addCustomMapping(gestureName, spokenText)
    }

    // Voice command callbacks
    override fun onListeningStarted() {
        listener?.onVoiceListeningStateChanged(true)
    }

    override fun onListeningStopped() {
        listener?.onVoiceListeningStateChanged(false)
    }

    override fun onCommandRecognized(command: SpeechToTextManager.VoiceCommand, rawText: String) {
        Log.d(TAG, "Voice command received: $command ($rawText)")

        when (command) {
            SpeechToTextManager.VoiceCommand.START -> startDetection()
            SpeechToTextManager.VoiceCommand.STOP -> stopDetection()
            SpeechToTextManager.VoiceCommand.PAUSE -> pauseDetection()
            SpeechToTextManager.VoiceCommand.RESUME -> resumeDetection()
            SpeechToTextManager.VoiceCommand.REPEAT -> repeatLastSpoken()
            SpeechToTextManager.VoiceCommand.CLEAR -> clearSentenceBuffer()
            SpeechToTextManager.VoiceCommand.MUTE -> mute()
            SpeechToTextManager.VoiceCommand.UNMUTE -> unmute()
            SpeechToTextManager.VoiceCommand.HELP -> speakHelp()
            SpeechToTextManager.VoiceCommand.SETTINGS -> listener?.onSettingsRequested()
            SpeechToTextManager.VoiceCommand.UNKNOWN -> {
                listener?.onUnknownVoiceCommand(rawText)
            }
        }

        listener?.onVoiceCommandReceived(command, rawText)
    }

    override fun onPartialResult(partialText: String) {
        listener?.onVoicePartialResult(partialText)
    }

    override fun onError(error: String) {
        listener?.onError(error)
    }

    // TTS callbacks
    override fun onSpeechStarted(utteranceId: String?) {
        listener?.onSpeechStarted()
    }

    override fun onSpeechCompleted(utteranceId: String?) {
        listener?.onSpeechCompleted()
    }

    override fun onSpeechError(utteranceId: String?, error: String) {
        listener?.onError("Speech error: $error")
    }

    private fun speakHelp() {
        val helpText = "Available commands are: start, stop, pause, resume, repeat, clear, mute, unmute, and settings."
        speak(helpText)
    }

    /**
     * Releases all resources
     */
    fun destroy() {
        ttsManager.shutdown()
        sttManager.destroy()
    }

    /**
     * Listener interface for gesture-speech events
     */
    interface GestureSpeechListener {
        fun onTtsReady()
        fun onGestureSpoken(gestureName: String, spokenText: String, confidence: Float)
        fun onSentenceUpdated(sentence: String)
        fun onSentenceCompleted(sentence: String)
        fun onDetectionStateChanged(isActive: Boolean)
        fun onMuteStateChanged(isMuted: Boolean)
        fun onVoiceListeningStateChanged(isListening: Boolean)
        fun onVoiceCommandReceived(command: SpeechToTextManager.VoiceCommand, rawText: String)
        fun onVoicePartialResult(partialText: String)
        fun onUnknownVoiceCommand(rawText: String)
        fun onSettingsRequested()
        fun onSpeechStarted()
        fun onSpeechCompleted()
        fun onError(error: String)
    }
}

