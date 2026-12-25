package com.akhm.study

import android.app.Application
import com.akhm.study.data.PhotoVault
import com.akhm.study.data.StudyDatabase
import com.akhm.study.data.StudyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AkhmApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var repository: StudyRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = StudyDatabase(this)
        val photoVault = PhotoVault(this)
        repository = StudyRepository(this, database, photoVault)
        appScope.launch {
            repository.initialize()
        }
    }
}
