package com.meutreino.app

import android.app.Application
import com.meutreino.app.data.TreinoDatabase
import com.meutreino.app.data.TreinoRepository

class TreinoApp : Application() {
    lateinit var repository: TreinoRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = TreinoRepository(this, TreinoDatabase.create(this))
    }
}
