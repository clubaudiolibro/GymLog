package it.clubaudiolibro.gymlog

import android.app.Application
import it.clubaudiolibro.gymlog.data.GymDatabase
import it.clubaudiolibro.gymlog.data.GymRepository
import it.clubaudiolibro.gymlog.data.Prefs
import it.clubaudiolibro.gymlog.timer.RestTimer
import it.clubaudiolibro.gymlog.timer.TimerNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Oggetti condivisi da tutta l'app. */
class AppContainer(app: Application) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db: GymDatabase = GymDatabase.create(app)
    val repo = GymRepository(db, scope)
    val prefs = Prefs(app)
    val timer = RestTimer()
    val notifier = TimerNotifier(app)
    val backups = it.clubaudiolibro.gymlog.backup.BackupManager(app, repo)

    init {
        scope.launch { repo.ensureSeeded() }
    }
}

class GymLogApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
