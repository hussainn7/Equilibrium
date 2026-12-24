package com.hussainn7.equilibrium.data.health

import androidx.health.connect.client.records.ExerciseSessionRecord
import com.hussainn7.equilibrium.core.model.Workout

/** What Health Connect adds up over the time of one workout. */
internal data class WorkoutTotals(
    val averageHR: Double? = null,
    val calories: Double? = null,
    val distanceMeters: Double? = null,
)

/** Workouts recorded by two apps at once count once. */
internal fun uniqueWorkouts(records: List<ExerciseSessionRecord>): List<ExerciseSessionRecord> = records
    .sortedByDescending { it.metadata.dataOrigin.packageName == FITBIT }
    .withoutOverlaps(start = { it.startTime }, end = { it.endTime })
    .sortedBy { it.startTime }

internal fun ExerciseSessionRecord.workout(totals: WorkoutTotals) = Workout(
    id = metadata.id.ifEmpty { "workout-${startTime.epochSecond}" },
    name = title?.takeIf { it.isNotBlank() } ?: workoutName(exerciseType),
    start = startTime,
    end = endTime,
    averageHR = totals.averageHR,
    calories = totals.calories,
    distanceMeters = totals.distanceMeters,
)

private fun workoutName(type: Int): String = when (type) {
    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Run"
    ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walk"
    ExerciseSessionRecord.EXERCISE_TYPE_BIKING, ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Ride"
    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER,
    -> "Swim"
    ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hike"
    ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
    ExerciseSessionRecord.EXERCISE_TYPE_PILATES -> "Pilates"
    ExerciseSessionRecord.EXERCISE_TYPE_ROWING, ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> "Rowing"
    ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> "Elliptical"
    ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING,
    ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE,
    -> "Stairs"
    ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "Intervals"
    ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
    ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
    ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS,
    -> "Strength"
    ExerciseSessionRecord.EXERCISE_TYPE_BOOT_CAMP, ExerciseSessionRecord.EXERCISE_TYPE_EXERCISE_CLASS -> "Cross training"
    ExerciseSessionRecord.EXERCISE_TYPE_SOCCER -> "Football"
    ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL -> "Basketball"
    ExerciseSessionRecord.EXERCISE_TYPE_TENNIS -> "Tennis"
    ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON -> "Badminton"
    ExerciseSessionRecord.EXERCISE_TYPE_ROCK_CLIMBING -> "Climbing"
    ExerciseSessionRecord.EXERCISE_TYPE_MARTIAL_ARTS, ExerciseSessionRecord.EXERCISE_TYPE_BOXING -> "Martial arts"
    ExerciseSessionRecord.EXERCISE_TYPE_DANCING -> "Dance"
    ExerciseSessionRecord.EXERCISE_TYPE_SKIING -> "Skiing"
    ExerciseSessionRecord.EXERCISE_TYPE_SNOWBOARDING -> "Snowboarding"
    else -> "Workout"
}
