package com.kingzcheung.xime.settings

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.util.zip.ZipFile
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ClipboardSettingsBackupTest {
    @Test fun exportedSettingsRoundTripWithoutReplacingLocalPinsOrRuntimeState() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = app.getSharedPreferences("clipboard_board", Context.MODE_PRIVATE)
        val switches = mapOf("keep_bar_on_delete" to true, "show_in_candidate_bar" to false,
            "close_after_paste" to false, "paste_to_top" to true, "snippet_chips" to false)
        prefs.edit().apply {
            switches.forEach { (key, value) -> putBoolean(key, value) }
            putInt("list_preview_lines", 4)
            putStringSet("pins", setOf("source"))
            putString("runtime", "source")
        }.commit()
        val zip = app.cacheDir.resolve("clipboard-settings.zip")
        BackupManager.exportTo(app, Uri.fromFile(zip), includePersonal = false).getOrThrow()
        ZipFile(zip).use { archive ->
            val entry = archive.getEntry(BackupManager.META_PREFIX + "prefs/clipboard_board.json")
            val data = archive.getInputStream(entry).use { BackupManager.parsePrefs(it.readBytes()) }
            assertEquals(switches.keys + "list_preview_lines", data.keys)
        }
        prefs.edit().clear().putStringSet("pins", setOf("local")).putString("runtime", "local").commit()
        // Same transaction and Android preference store as restoreArchive, without restarting Rime.
        BackupRestoreTransaction.restore(app.filesDir, BackupManager.preferenceStore(app), zip.readBytes()).getOrThrow()
        switches.forEach { (key, value) -> assertEquals(key, value, prefs.all[key]) }
        assertEquals(4, prefs.all["list_preview_lines"])
        assertEquals(setOf("local"), prefs.all["pins"])
        assertEquals("local", prefs.all["runtime"])
    }
}
