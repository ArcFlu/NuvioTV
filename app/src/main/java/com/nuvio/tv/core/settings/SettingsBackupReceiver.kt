package com.nuvio.tv.core.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.nuvio.tv.core.sync.ProfileSettingsSyncService
import com.nuvio.tv.data.local.DebugSettingsDataStore
import com.nuvio.tv.domain.model.MemberTier
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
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
    @Inject lateinit var debugSettings: DebugSettingsDataStore

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != ACTION_EXPORT && action != ACTION_IMPORT) return
        val file = File(context.getExternalFilesDir(null), FILE_NAME)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (action == ACTION_EXPORT) {
                    // A file pushed with adb is owned by the shell user and cannot be overwritten by the app, but the
                    // app can delete it (it owns the directory), so replace rather than overwrite.
                    file.delete()
                    file.writeText(withDebugSettings(syncService.exportActiveProfileSettingsJson()))
                    Log.i(TAG, "Exported settings to ${file.absolutePath} (${file.length()} bytes)")
                } else if (!file.exists()) {
                    Log.e(TAG, "Import failed: ${file.absolutePath} not found")
                } else {
                    val text = file.readText()
                    restoreDebugSettings(text)
                    val result = syncService.importActiveProfileSettingsJson(text)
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

    /** Device-local debug settings (member tier and the two debug toggles) are not synced, so a reinstall loses them. */
    private suspend fun withDebugSettings(profileJson: String): String {
        val debug = buildJsonObject {
            debugSettings.memberTier.first()?.let { put("member_tier", it.name) }
            put("account_tab_enabled", debugSettings.accountTabEnabled.first())
            put("sync_code_features_enabled", debugSettings.syncCodeFeaturesEnabled.first())
        }
        return JsonObject(Json.parseToJsonElement(profileJson).jsonObject + ("debug" to debug)).toString()
    }

    private suspend fun restoreDebugSettings(text: String) {
        val debug = Json.parseToJsonElement(text).jsonObject["debug"] as? JsonObject ?: return
        debugSettings.setMemberTier(debug["member_tier"]?.jsonPrimitive?.content?.let { runCatching { MemberTier.valueOf(it) }.getOrNull() })
        debug["account_tab_enabled"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()?.let { debugSettings.setAccountTabEnabled(it) }
        debug["sync_code_features_enabled"]?.jsonPrimitive?.content?.toBooleanStrictOrNull()?.let { debugSettings.setSyncCodeFeaturesEnabled(it) }
    }

    companion object {
        const val ACTION_EXPORT = "com.nuvio.tv.SETTINGS_EXPORT"
        const val ACTION_IMPORT = "com.nuvio.tv.SETTINGS_IMPORT"
        const val FILE_NAME = "settings-backup.json"
        private const val TAG = "SettingsBackup"
    }
}
