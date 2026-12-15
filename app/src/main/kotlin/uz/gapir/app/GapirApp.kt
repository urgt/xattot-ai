package uz.gapir.app

import android.app.Application
import android.content.ComponentCallbacks2
import kotlinx.coroutines.launch

class GapirApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND && container.currentWork() == null) {
            container.scope.launch { container.engine.release() }
        }
    }
}
