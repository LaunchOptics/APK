package com.launchoptics.osvirtualizer

import android.app.Application
import com.launchoptics.osvirtualizer.data.VmRepository
import com.launchoptics.osvirtualizer.engine.QemuProcessManager

class OsVirtualizerApp : Application() {

    val vmRepository: VmRepository by lazy { VmRepository(this) }
    val qemuProcessManager: QemuProcessManager by lazy { QemuProcessManager(this) }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: OsVirtualizerApp
            private set
    }
}
