/*
 * SpeechToTextManager.kt
 * Handles Speech-to-Text functionality for voice commands
 */
package com.google.mediapipe.examples.gesturerecognizer.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.Locale

/**
 * Manages Speech-to-Text functionality for voice commands.
 * Supports commands like "start", "stop", "pause", etc.
 */
class SpeechToTextManager(
    private val context: Context,
    private val commandListener: VoiceCommandListener? = null
) {

    companion object {
        private const val TAG = "SpeechToTextManager"

        // Supported voice commands
        val COMMAND_START = listOf("start", "begin", "go", "detect", "start detection")
        val COMMAND_STOP = listOf("stop", "end", "finish", "stop detection", "halt")
        val COMMAND_PAUSE = listOf("pause", "wait", "hold")
        val COMMAND_RESUME = listOf("resume", "continue", "unpause")
        val COMMAND_REPEAT = listOf("repeat", "say again", "again")
        val COMMAND_CLEAR = listOf("clear", "reset", "new")
        val COMMAND_HELP = listOf("help", "commands", "what can you do")
        val COMMAND_SETTINGS = listOf("settings", "options", "preferences")
        val COMMAND_MUTE = listOf("mute", "quiet", "silence")
        val COMMAND_UNMUTE = listOf("unmute", "speak", "voice on")
    }

    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false
    private var continuousListening = false
    private var currentLocale: Locale = Locale.getDefault()

    /**
     * Voice command types that can be recognized
     */
    enum class VoiceCommand {
        START,
        STOP,
        PAUSE,
        RESUME,
        REPEAT,
        CLEAR,
        HELP,
        SETTINGS,
        MUTE,
        UNMUTE,
        UNKNOWN
    }

    /**
     * Checks if speech recognition is available on this device
     */
    fun isAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    /**
     * Checks if the app has the required audio permission
     */
    fun hasPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Initializes the speech recognizer
     */
    fun initialize(): Boolean {
        if (!isAvailable()) {
            Log.e(TAG, "Speech recognition not available on this device")
            return false
        }

        if (!hasPermission()) {
            Log.e(TAG, "RECORD_AUDIO permission not granted")
            return false
        }

        try {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer?.setRecognitionListener(createRecognitionListener())
            Log.d(TAG, "SpeechRecognizer initialized successfully")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize SpeechRecognizer: ${e.message}")
            return false
        }
    }

    private fun createRecognitionListener(): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                commandListener?.onListeningStarted()
                Log.d(TAG, "Ready for speech")
            }

            override fun onBeginningOfSpeech() {
                Log.d(TAG, "Speech detected")
            }

            override fun onRmsChanged(rmsdB: Float) {
                // Volume level changed - can be used for UI feedback
            }

            override fun onBufferReceived(buffer: ByteArray?) {
                // Audio buffer received
            }

            override fun onEndOfSpeech() {
                isListening = false
                Log.d(TAG, "End of speech")
            }

            override fun onError(error: Int) {
                isListening = false
                val errorMessage = getErrorMessage(error)
                Log.e(TAG, "Speech recognition error: $errorMessage")
                commandListener?.onError(errorMessage)

                // Restart listening if continuous mode is enabled
                if (continuousListening && error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    startListening()
                }
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    val spokenText = matches[0].lowercase()
                    Log.d(TAG, "Recognized: $spokenText")

                    val command = parseCommand(spokenText)
                    commandListener?.onCommandRecognized(command, spokenText)
                }

                // Restart listening if continuous mode is enabled
                if (continuousListening) {
                    startListening()
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    commandListener?.onPartialResult(matches[0])
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {
                // Additional events
            }
        }
    }

    /**
     * Parses spoken text to identify the command
     */
    private fun parseCommand(spokenText: String): VoiceCommand {
        val text = spokenText.lowercase().trim()

        return when {
            COMMAND_START.any { text.contains(it) } -> VoiceCommand.START
            COMMAND_STOP.any { text.contains(it) } -> VoiceCommand.STOP
            COMMAND_PAUSE.any { text.contains(it) } -> VoiceCommand.PAUSE
            COMMAND_RESUME.any { text.contains(it) } -> VoiceCommand.RESUME
            COMMAND_REPEAT.any { text.contains(it) } -> VoiceCommand.REPEAT
            COMMAND_CLEAR.any { text.contains(it) } -> VoiceCommand.CLEAR
            COMMAND_HELP.any { text.contains(it) } -> VoiceCommand.HELP
            COMMAND_SETTINGS.any { text.contains(it) } -> VoiceCommand.SETTINGS
            COMMAND_MUTE.any { text.contains(it) } -> VoiceCommand.MUTE
            COMMAND_UNMUTE.any { text.contains(it) } -> VoiceCommand.UNMUTE
            else -> VoiceCommand.UNKNOWN
        }
    }

    /**
     * Starts listening for voice commands
     * @param continuous If true, automatically restarts after recognition
     */
    fun startListening(continuous: Boolean = false) {
        if (speechRecognizer == null) {
            if (!initialize()) {
                commandListener?.onError("Failed to initialize speech recognizer")
                return
            }
        }

        if (isListening) {
            Log.d(TAG, "Already listening")
            return
        }

        continuousListening = continuous

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLocale.toString())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }

        try {
            speechRecognizer?.startListening(intent)
            Log.d(TAG, "Started listening for voice commands")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start listening: ${e.message}")
            commandListener?.onError("Failed to start voice recognition")
        }
    }

    /**
     * Stops listening for voice commands
     */
    fun stopListening() {
        continuousListening = false
        speechRecognizer?.stopListening()
        isListening = false
        commandListener?.onListeningStopped()
        Log.d(TAG, "Stopped listening")
    }

    /**
     * Cancels any ongoing recognition
     */
    fun cancel() {
        continuousListening = false
        speechRecognizer?.cancel()
        isListening = false
    }

    /**
     * Sets the language for speech recognition
     */
    fun setLanguage(locale: Locale) {
        currentLocale = locale
    }

    /**
     * Checks if currently listening
     */
    fun isListening(): Boolean = isListening

    /**
     * Returns a list of supported commands for help
     */
    fun getSupportedCommands(): Map<VoiceCommand, List<String>> {
        return mapOf(
            VoiceCommand.START to COMMAND_START,
            VoiceCommand.STOP to COMMAND_STOP,
            VoiceCommand.PAUSE to COMMAND_PAUSE,
            VoiceCommand.RESUME to COMMAND_RESUME,
            VoiceCommand.REPEAT to COMMAND_REPEAT,
            VoiceCommand.CLEAR to COMMAND_CLEAR,
            VoiceCommand.HELP to COMMAND_HELP,
            VoiceCommand.SETTINGS to COMMAND_SETTINGS,
            VoiceCommand.MUTE to COMMAND_MUTE,
            VoiceCommand.UNMUTE to COMMAND_UNMUTE
        )
    }

    private fun getErrorMessage(errorCode: Int): String {
        return when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
            SpeechRecognizer.ERROR_CLIENT -> "Client error"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Insufficient permissions"
            SpeechRecognizer.ERROR_NETWORK -> "Network error"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
            SpeechRecognizer.ERROR_NO_MATCH -> "No speech match found"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer is busy"
            SpeechRecognizer.ERROR_SERVER -> "Server error"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Speech timeout"
            else -> "Unknown error: $errorCode"
        }
    }

    /**
     * Releases resources. Call this when done using the manager.
     */
    fun destroy() {
        cancel()
        speechRecognizer?.destroy()
        speechRecognizer = null
        Log.d(TAG, "SpeechRecognizer destroyed")
    }

    /**
     * Listener interface for voice command events
     */
    interface VoiceCommandListener {
        fun onListeningStarted()
        fun onListeningStopped()
        fun onCommandRecognized(command: VoiceCommand, rawText: String)
        fun onPartialResult(partialText: String)
        fun onError(error: String)
    }
}

