package id.xiaosystems.kostmanage.app

import android.app.Application
import id.xiaosystems.kostmanage.core.files.AppTempCleanup

class KostBahagiaApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        AppTempCleanup.cleanStaleTempFiles(this)
        container = AppContainer(this)
    }
}
