package com.nuvio.tv.core.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.nuvio.tv.core.sync.ProfileSettingsSyncService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/**
 * Settings backup over adb. The file lives in the app's external files dir, which adb can read and write:
 *   am broadcast -n com.nuvio.app/com.nuvio.tv.core.settings.SettingsBackupReceiver -a com.nuvio.tv.SETTINGS_EXPORT
 *   am broadcast -n com.nuvio.app/com.nuvio.tv.core.settings.SettingsBackupReceiver -a com.nuvio.tv.SETTINGS_IMPORT
 * Result is in logcat under tag SettingsBackup.
 */
@AndroidEntryPoint
class SettingsBackupReceiver : BroadcastReceiver() {

    @Inject lateinit var syncService: ProfileSettingsSyncService

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ACTION_EXPORT && action != ACTION_IMPORT) return
        val file = File(context.getExternalFilesDir(null), FILE_NAME)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (action == ACTION_EXPORT) {
                    file.writeText(syncService.exportActiveProfileSettingsJson())
                    Log.i(TAG, "Exported settings to ${file.absolutePath} (${file.length()} bytes)")
                } else if (!file.exists()) {
                    Log.e(TAG, "Import failed: ${file.absolutePath} not found")
                } else {
                    val result = syncService.importActiveProfileSettingsJson(file.readText())
                    if (result.isSuccess) Log.i(TAG, "Imported settings from ${file.absolutePath}")
                    else Log.e(TAG, "Import failed", result.exceptionOrNull())
                }
            } catch (e: Exception) {
                Log.e(TAG, "Settings backup failed", e)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_EXPORT = "com.nuvio.tv.SETTINGS_EXPORT"
        const val ACTION_IMPORT = "com.nuvio.tv.SETTINGS_IMPORT"
        const val FILE_NAME = "settings-backup.json"
        private const val TAG = "SettingsBackup"
    }
}
