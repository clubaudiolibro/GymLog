package it.clubaudiolibro.gymlog.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import it.clubaudiolibro.gymlog.domain.unitOf
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Chi aggiorna l'app non deve perdere niente. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MigrationTest {
    @Test fun daVersione1IDatiRestanoEGliEserciziSonoInKg() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val name = "migrazione.db"
        val schema = Json.parseToJsonElement(File("schemas/it.clubaudiolibro.gymlog.data.GymDatabase/1.json").readText()).jsonObject["database"]!!.jsonObject
        val file = ctx.getDatabasePath(name).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            for (e in schema["entities"]!!.jsonArray) {
                val o = e.jsonObject
                old.execSQL(o["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", o["tableName"]!!.jsonPrimitive.content))
            }
            for (q in schema["setupQueries"]!!.jsonArray) old.execSQL(q.jsonPrimitive.content)
            old.execSQL("INSERT INTO exercises (id, name, createdAt, updatedAt) VALUES ('e1', 'Crunch ai cavi', 't', 't')")
            old.execSQL("INSERT INTO workout_items (id, workoutId, kind, exerciseId, position, sets, reps, weight, createdAt) VALUES ('w1', 'w', 'exercise', 'e1', 10, 3, 30, 26.0, 't')")
            old.version = 1
        }
        val db = GymDatabase.create(ctx, name)
        val d = runBlocking { GymRepository(db, MainScope()).snapshot() }
        db.close()
        assertEquals("Crunch ai cavi", d.exercises.single().name)
        assertEquals(KG, d.unitOf(d.exercises.single()))
        assertEquals(Values(3, 30, 26.0), d.workoutItems.single().values())
        assertEquals(DEFAULT_UNITS, d.units)
    }
}
