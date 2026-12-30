package it.clubaudiolibro.gymlog.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class Converters {
    @TypeConverter fun fromList(v: List<Int>): String = v.joinToString(",")
    @TypeConverter fun toList(v: String): List<Int> = v.split(",").mapNotNull { it.trim().toIntOrNull() }
}

/** Versione del formato dei dati (database e file di backup). */
const val SCHEMA_VERSION = 2

/** 1 → 2: unità di misura. Gli esercizi esistenti restano in kg. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `units` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `symbol` TEXT NOT NULL, `step` REAL NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("ALTER TABLE `exercises` ADD COLUMN `unitId` TEXT")
        for (u in DEFAULT_UNITS) {
            db.execSQL("INSERT INTO `units` (`id`, `name`, `symbol`, `step`) VALUES (?, ?, ?, ?)", arrayOf<Any>(u.id, u.name, u.symbol, u.step))
        }
    }
}

@Database(
    entities = [
        Muscle::class, Equipment::class, Exercise::class, ExerciseMuscle::class, ExerciseGroup::class,
        GroupItem::class, Workout::class, WorkoutItem::class, ActivityType::class, DiaryEntry::class,
        Measurement::class, Settings::class, WeightUnit::class,
    ],
    version = SCHEMA_VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class GymDatabase : RoomDatabase() {
    abstract fun dao(): GymDao

    companion object {
        fun create(context: Context, name: String = "gymlog.db"): GymDatabase =
            Room.databaseBuilder(context.applicationContext, GymDatabase::class.java, name).addMigrations(MIGRATION_1_2).build()
    }
}
