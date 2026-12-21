package it.clubaudiolibro.gymlog.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter fun fromList(v: List<Int>): String = v.joinToString(",")
    @TypeConverter fun toList(v: String): List<Int> = v.split(",").mapNotNull { it.trim().toIntOrNull() }
}

/** Versione del formato dei dati (database e file di backup). */
const val SCHEMA_VERSION = 1

@Database(
    entities = [
        Muscle::class, Equipment::class, Exercise::class, ExerciseMuscle::class, ExerciseGroup::class,
        GroupItem::class, Workout::class, WorkoutItem::class, ActivityType::class, DiaryEntry::class,
        Measurement::class, Settings::class,
    ],
    version = SCHEMA_VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class GymDatabase : RoomDatabase() {
    abstract fun dao(): GymDao

    companion object {
        fun create(context: Context): GymDatabase =
            Room.databaseBuilder(context.applicationContext, GymDatabase::class.java, "gymlog.db").build()
    }
}
