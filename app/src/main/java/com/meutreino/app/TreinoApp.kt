package com.meutreino.app

import android.app.Application
import com.meutreino.app.data.Seeder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.meutreino.app.data.Prefs
import com.meutreino.app.data.TreinoDatabase
import com.meutreino.app.data.TreinoRepository
import com.meutreino.app.notify.Notifications
import com.meutreino.app.notify.Reminders

class TreinoApp : Application() {
    lateinit var prefs: Prefs
        private set
    lateinit var repository: TreinoRepository
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        repository = TreinoRepository(this, TreinoDatabase.create(this), prefs)
        Notifications.createChannels(this)
        Reminders.reschedule(this)
        // Fichas e fotos que já vêm no app (uma vez só)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            Seeder.run(this@TreinoApp, repository)
            repository.refreshWidget()
        }
    }
}
