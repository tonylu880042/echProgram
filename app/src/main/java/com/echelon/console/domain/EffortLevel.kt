package com.echelon.console.domain

/**
 * How hard a segment should feel, written explicitly by the program catalog.
 * It is never derived from speed or incline.
 */
enum class EffortLevel(val level: Int, val label: String, val talkTest: String) {
    EASY(1, "EASY", "You can hold a full conversation."),
    MODERATE(2, "MODERATE", "You can talk in full sentences."),
    HARD(3, "HARD", "You can speak in short phrases."),
    VERY_HARD(4, "VERY HARD", "Only a few words at a time."),
    MAX(5, "MAX", "Hard to speak at all."),
}
