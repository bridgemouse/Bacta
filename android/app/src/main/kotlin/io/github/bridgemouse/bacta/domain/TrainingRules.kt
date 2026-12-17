package io.github.bridgemouse.bacta.domain

/** [chronic] is Garmin's chronic load; [state] says where the acute load sits against Garmin's optimal range. */
data class LoadRatio(val value: Double, val chronic: Double, val state: Band)

object TrainingRules {
    /**
     * Garmin's optimal acute:chronic range is 0.8 to 1.5. Checked on the live database: the stored
     * `training_load_max / training_load_min` is exactly 1.875 = 1.5 / 0.8 every day, and `acute / (min / 0.8)` matches the
     * `dailyAcuteChronicWorkloadRatio` in Garmin's own payload, so chronic load is recovered from the stored range.
     */
    const val OPTIMAL_LOW = 0.8
    const val OPTIMAL_HIGH = 1.5

    /** The range the load-ratio track shows. Wide enough to hold Garmin's 0.8 to 1.5 zone with room on both sides; a drawing choice, not a Garmin value. */
    const val RATIO_TRACK_MIN = 0.5
    const val RATIO_TRACK_MAX = 2.0

    /** Where a ratio sits along the track, 0 to 1, clamped so an extreme ratio stays on the card. */
    fun ratioTrackPosition(ratio: Double): Float = ((ratio - RATIO_TRACK_MIN) / (RATIO_TRACK_MAX - RATIO_TRACK_MIN)).coerceIn(0.0, 1.0).toFloat()

    private const val NEG = Double.NEGATIVE_INFINITY

    /** Training Effect from which an activity counts as having an effect at all; below it (no benefit, minor) a score is plain, not a warning. */
    const val EFFECT_MAINTAINING = 2.0

    /** Garmin's Training Effect scale, 0.0 to 5.0 (Garmin owner's manuals, "About Training Effect"); newer manuals say "impacts" where older ones say "improves". */
    private val effectBands = BandTable(
        listOf(
            BandRow(5.0, Band("Overreaching", Tone.Flag)),
            BandRow(4.0, Band("Highly improving", Tone.Positive)),
            BandRow(3.0, Band("Improving", Tone.Positive)),
            BandRow(EFFECT_MAINTAINING, Band("Maintaining", Tone.Caution)),
            BandRow(1.0, Band("Minor", Tone.Caution)),
            BandRow(NEG, Band("No benefit", Tone.Caution)),
        ),
    )

    fun trainingEffectBand(te: Double?): Band? = effectBands.select(te)?.value

    private val low = Band("Low", Tone.Caution)
    private val optimal = Band("Optimal", Tone.Positive)
    private val high = Band("High", Tone.Flag)

    /** Where today's acute load falls against Garmin's own optimal range for the day. */
    fun loadState(load: Double?, min: Double?, max: Double?): Band? = when {
        load == null || min == null || max == null -> null
        load < min -> low
        load > max -> high
        else -> optimal
    }

    fun loadRatio(acute: Double?, min: Double?, max: Double?): LoadRatio? {
        if (acute == null || min == null || min <= 0.0) return null
        val chronic = min / OPTIMAL_LOW
        val ratio = acute / chronic
        val state = when {
            ratio < OPTIMAL_LOW - 1e-9 -> low
            ratio > OPTIMAL_HIGH + 1e-9 -> high
            else -> optimal
        }
        return LoadRatio(ratio, chronic, state)
    }

    /** Whole-number shares of today's zone time that add up to exactly 100; null when there is no zone time at all. */
    fun zonePercents(minutes: List<Double?>): List<Int>? {
        val parts = minutes.map { it ?: 0.0 }
        val total = parts.sum()
        if (total <= 0.0) return null
        val exact = parts.map { it * 100.0 / total }
        val floors = exact.map { kotlin.math.floor(it).toInt() }.toMutableList()
        val order = exact.indices.sortedByDescending { exact[it] - floors[it] }
        repeat(100 - floors.sum()) { floors[order[it]]++ }
        return floors
    }

    /**
     * Shares of the weekly goal covered by moderate minutes and by (doubled) vigorous minutes, stacked in that order and together
     * never past full. A goal of zero or less gives no shares rather than dividing by zero.
     */
    fun intensityShares(moderate: Double, vigorous: Double, goal: Int): Pair<Float, Float> {
        if (goal <= 0) return 0f to 0f
        val moderateShare = (moderate / goal).coerceIn(0.0, 1.0)
        val vigorousShare = (2 * vigorous / goal).coerceIn(0.0, 1.0 - moderateShare)
        return moderateShare.toFloat() to vigorousShare.toFloat()
    }

    /** Garmin counts vigorous minutes twice toward the weekly intensity goal. */
    fun intensityPoints(moderate: Double, vigorous: Double): Double = moderate + 2 * vigorous

    /** Whole years the fitness age is below (positive) or above (negative) Garmin's own chronological age, compared as shown. */
    fun fitnessAgeGap(fitnessAge: Double?, chronologicalAge: Double?): Int? =
        if (fitnessAge == null || chronologicalAge == null) null else Math.round(chronologicalAge).toInt() - Math.round(fitnessAge).toInt()
}
