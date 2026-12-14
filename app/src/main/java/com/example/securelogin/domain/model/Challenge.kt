package com.example.securelogin.domain.model

enum class ChallengeDifficulty(val label: String) { EASY("Easy"), MEDIUM("Medium"), HARD("Hard") }

enum class ChallengeStatus { LOCKED, AVAILABLE, IN_PROGRESS, COMPLETED }

/** The seven challenges, in the order they must be completed (easiest first). */
enum class ChallengeType(val title: String, val difficulty: ChallengeDifficulty, val usesCamera: Boolean = false) {
    SILENT_MODE("Silent Mode", ChallengeDifficulty.EASY),
    LIGHT_CHECK("Light Check", ChallengeDifficulty.EASY),
    PROXIMITY_LOCK("Proximity Lock", ChallengeDifficulty.EASY),
    STEP_CHALLENGE("Step Challenge", ChallengeDifficulty.MEDIUM),
    ROTATION("Rotation Challenge", ChallengeDifficulty.MEDIUM),
    FINGER_RECOGNITION("Finger Recognition", ChallengeDifficulty.HARD, usesCamera = true),
    COLOR_SEQUENCE("Color Sequence", ChallengeDifficulty.HARD, usesCamera = true),
}

data class SecurityChallenge(
    val type: ChallengeType,
    val status: ChallengeStatus,
) {
    /** 1-based position, shown as "Challenge 02" while locked. */
    val number: Int get() = type.ordinal + 1
}

/** Every color the camera can name; any of them can appear in the required sequence. */
enum class PaletteColor(val label: String, val chromatic: Boolean = true) {
    RED("Red"),
    ORANGE("Orange"),
    YELLOW("Yellow"),
    GREEN("Green"),
    CYAN("Cyan"),
    BLUE("Blue"),
    PURPLE("Purple"),
    PINK("Pink"),
    BROWN("Brown"),
    WHITE("White", chromatic = false),
    GRAY("Gray", chromatic = false),
    BLACK("Black", chromatic = false),
}

/**
 * One analysed frame: [detected] is the name shown to the user; [match] is the same color only
 * when it is clear enough to verify a sequence step (saturated colors must not be pale or dim).
 */
data class ColorReading(val detected: PaletteColor?, val match: PaletteColor?)

/** Live data for the challenge currently being attempted. */
sealed interface ChallengeProgress {
    data class Ringer(val mode: RingerState) : ChallengeProgress
    data class Brightness(val percent: Int, val automatic: Boolean) : ChallengeProgress
    data class Proximity(val covered: Boolean, val fraction: Float) : ChallengeProgress
    data class Steps(val count: Int, val target: Int) : ChallengeProgress
    data class Rotation(val stage: RotationStage, val tiltDegrees: Float) : ChallengeProgress
    data class Fingers(val handCount: Int, val detected: Int?, val fraction: Float) : ChallengeProgress
    data class Colors(val verified: Int, val detected: PaletteColor?, val fraction: Float) : ChallengeProgress
}

enum class RingerState(val label: String) { NORMAL("Sound"), VIBRATE("Vibrate"), SILENT("Silent") }

enum class RotationStage(val instruction: String) {
    TILT_RIGHT("Tilt your device to the right"),
    TILT_LEFT("Now tilt it to the left"),
    RETURN_CENTER("Return it to the upright position"),
    DONE("Sequence complete"),
}
