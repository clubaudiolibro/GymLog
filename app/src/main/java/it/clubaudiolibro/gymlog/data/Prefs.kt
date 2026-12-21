package it.clubaudiolibro.gymlog.data

import android.content.Context
import it.clubaudiolibro.gymlog.domain.StatsKinds

/**
 * Preferenze che restano solo su questo telefono (non fanno parte del backup):
 * vista del diario, scelta delle statistiche e spunte dell'allenamento in corso.
 */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("gymlog_prefs", Context.MODE_PRIVATE)

    var diaryAsList: Boolean
        get() = sp.getBoolean("diary_list", false)
        set(v) = sp.edit().putBoolean("diary_list", v).apply()

    var statsKinds: StatsKinds
        get() {
            val w = sp.getBoolean("stats_w", true)
            val a = sp.getBoolean("stats_a", false)
            return if (w || a) StatsKinds(w, a) else StatsKinds()
        }
        set(v) {
            if (!v.workouts && !v.activities) return // almeno uno sempre acceso
            sp.edit().putBoolean("stats_w", v.workouts).putBoolean("stats_a", v.activities).apply()
        }

    /** Abbiamo già chiesto il permesso per le notifiche del timer? (Si chiede una volta sola.) */
    var askedNotifications: Boolean
        get() = sp.getBoolean("asked_notifications", false)
        set(v) = sp.edit().putBoolean("asked_notifications", v).apply()

    /** Spunte dell'allenamento in corso (restano anche chiudendo l'app). */
    fun checked(workoutId: String): Set<String> = sp.getStringSet("checked.$workoutId", emptySet()) ?: emptySet()

    fun setChecked(workoutId: String, keys: Set<String>) {
        val e = sp.edit()
        if (keys.isEmpty()) e.remove("checked.$workoutId") else e.putStringSet("checked.$workoutId", keys.toSet())
        e.apply()
    }
}
