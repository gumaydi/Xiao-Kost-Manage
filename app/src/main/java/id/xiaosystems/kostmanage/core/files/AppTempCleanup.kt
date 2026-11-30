package id.xiaosystems.kostmanage.core.files

import android.content.Context
import java.io.File

object AppTempCleanup {
    fun cleanStaleTempFiles(context: Context) {
        runCatching {
            val backupTempDir = File(context.cacheDir, "backup_tmp")
            if (backupTempDir.exists()) {
                backupTempDir.deleteRecursively()
            }
            val exportsDir = File(context.cacheDir, "exports")
            if (exportsDir.exists()) {
                exportsDir.deleteRecursively()
            }
        }
    }
}
