package com.example

import android.app.Application
import com.example.data.NimactRepository
import com.example.data.db.NimactDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class NimactApplication : Application() {
    val database: NimactDatabase by lazy { NimactDatabase.getInstance(this) }
    val repository: NimactRepository by lazy { NimactRepository(database) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        installCrashLogger()
        appScope.launch {
            repository.ensureDefaultsSeeded()
        }
    }

    private fun installCrashLogger() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val logFile = File(filesDir, "nimact_crash.log")
                logFile.appendText("\n--- ${System.currentTimeMillis()} ---\n$sw\n")
            } catch (_: Exception) {
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }
}
