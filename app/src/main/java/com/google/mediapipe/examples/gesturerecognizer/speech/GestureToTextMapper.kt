/*
 * GestureToTextMapper.kt
 * Maps MediaPipe gesture names to spoken text/words
 */
package com.google.mediapipe.examples.gesturerecognizer.speech

/**
 * Maps recognized gesture names to human-readable spoken text.
 * This class provides a centralized mapping for all supported gestures.
 */
object GestureToTextMapper {

    /**
     * Gesture categories supported by MediaPipe Gesture Recognizer
     */
    enum class GestureType(val gestureName: String, val spokenText: String) {
        // Standard MediaPipe gestures
        NONE("None", ""),
        CLOSED_FIST("Closed_Fist", "Fist"),
        OPEN_PALM("Open_Palm", "Hello"),
        POINTING_UP("Pointing_Up", "Up"),
        THUMB_DOWN("Thumb_Down", "No"),
        THUMB_UP("Thumb_Up", "Yes"),
        VICTORY("Victory", "Peace"),
        I_LOVE_YOU("ILoveYou", "I love you"),

        // Extended gesture mappings (for custom trained models)
        WAVE("Wave", "Goodbye"),
        OK("OK", "Okay"),
        STOP("Stop", "Stop"),
        CALL_ME("Call_Me", "Call me"),
        ROCK("Rock", "Rock on"),

        // Sign Language alphabet (for future expansion)
        LETTER_A("Letter_A", "A"),
        LETTER_B("Letter_B", "B"),
        LETTER_C("Letter_C", "C"),
        LETTER_D("Letter_D", "D"),
        LETTER_E("Letter_E", "E"),
        LETTER_F("Letter_F", "F"),
        LETTER_G("Letter_G", "G"),
        LETTER_H("Letter_H", "H"),
        LETTER_I("Letter_I", "I"),
        LETTER_J("Letter_J", "J"),
        LETTER_K("Letter_K", "K"),
        LETTER_L("Letter_L", "L"),
        LETTER_M("Letter_M", "M"),
        LETTER_N("Letter_N", "N"),
        LETTER_O("Letter_O", "O"),
        LETTER_P("Letter_P", "P"),
        LETTER_Q("Letter_Q", "Q"),
        LETTER_R("Letter_R", "R"),
        LETTER_S("Letter_S", "S"),
        LETTER_T("Letter_T", "T"),
        LETTER_U("Letter_U", "U"),
        LETTER_V("Letter_V", "V"),
        LETTER_W("Letter_W", "W"),
        LETTER_X("Letter_X", "X"),
        LETTER_Y("Letter_Y", "Y"),
        LETTER_Z("Letter_Z", "Z"),

        // Common phrases
        THANK_YOU("Thank_You", "Thank you"),
        PLEASE("Please", "Please"),
        SORRY("Sorry", "Sorry"),
        HELP("Help", "Help"),
        WATER("Water", "Water"),
        FOOD("Food", "Food"),
        YES_SIGN("Yes_Sign", "Yes"),
        NO_SIGN("No_Sign", "No");

        companion object {
            private val gestureMap = values().associateBy { it.gestureName.lowercase() }

            fun fromGestureName(name: String): GestureType {
                return gestureMap[name.lowercase()] ?: NONE
            }
        }
    }

    // Custom mappings that can be modified at runtime
    private val customMappings = mutableMapOf<String, String>()

    /**
     * Gets the spoken text for a gesture name
     * @param gestureName The name of the gesture from MediaPipe
     * @return The text to be spoken, or the gesture name if no mapping exists
     */
    fun getSpokenText(gestureName: String): String {
        // First check custom mappings
        customMappings[gestureName.lowercase()]?.let { return it }

        // Then check predefined mappings
        val gestureType = GestureType.fromGestureName(gestureName)
        return if (gestureType != GestureType.NONE || gestureName.equals("None", ignoreCase = true)) {
            gestureType.spokenText
        } else {
            // Return the gesture name itself if no mapping found (for custom trained gestures)
            gestureName.replace("_", " ")
        }
    }

    /**
     * Adds a custom gesture-to-text mapping
     * @param gestureName The name of the gesture
     * @param spokenText The text to speak for this gesture
     */
    fun addCustomMapping(gestureName: String, spokenText: String) {
        customMappings[gestureName.lowercase()] = spokenText
    }

    /**
     * Removes a custom mapping
     * @param gestureName The gesture name to remove
     */
    fun removeCustomMapping(gestureName: String) {
        customMappings.remove(gestureName.lowercase())
    }

    /**
     * Gets all available gesture mappings (predefined + custom)
     */
    fun getAllMappings(): Map<String, String> {
        val allMappings = mutableMapOf<String, String>()

        // Add predefined mappings
        GestureType.values().forEach { gestureType ->
            if (gestureType.spokenText.isNotEmpty()) {
                allMappings[gestureType.gestureName] = gestureType.spokenText
            }
        }

        // Add/override with custom mappings
        allMappings.putAll(customMappings)

        return allMappings.toMap()
    }

    /**
     * Clears all custom mappings
     */
    fun clearCustomMappings() {
        customMappings.clear()
    }

    /**
     * Checks if a gesture should be spoken (non-empty and not "None")
     */
    fun shouldSpeak(gestureName: String): Boolean {
        if (gestureName.equals("None", ignoreCase = true)) return false
        val spokenText = getSpokenText(gestureName)
        return spokenText.isNotEmpty()
    }
}

