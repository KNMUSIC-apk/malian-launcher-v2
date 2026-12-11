package vn.malian.launcher.data

import android.content.Context
import vn.malian.launcher.MalianApp

class SettingsStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs get() = appContext.getSharedPreferences("malian", Context.MODE_PRIVATE)

    fun get(): Settings = Settings(
        gameDir = prefs.getString(KEY_GAME_DIR, null)
            ?: MalianApp.defaultGameDir(appContext).absolutePath,
        defaultRamMb = prefs.getInt(KEY_RAM, 3072),
        renderer = prefs.getString(KEY_RENDERER, "auto") ?: "auto",
        selectedRuntime = prefs.getString(KEY_RUNTIME, "") ?: "",
        runtimeRepo = prefs.getString(KEY_RUNTIME_REPO, Settings.DEFAULT_RUNTIME_REPO)
            ?: Settings.DEFAULT_RUNTIME_REPO,
        showSnapshots = prefs.getBoolean(KEY_SNAPSHOTS, false)
    )

    fun save(s: Settings) {
        prefs.edit()
            .putString(KEY_GAME_DIR, s.gameDir)
            .putInt(KEY_RAM, s.defaultRamMb)
            .putString(KEY_RENDERER, s.renderer)
            .putString(KEY_RUNTIME, s.selectedRuntime)
            .putString(KEY_RUNTIME_REPO, s.runtimeRepo)
            .putBoolean(KEY_SNAPSHOTS, s.showSnapshots)
            .apply()
    }

    private companion object {
        const val KEY_GAME_DIR = "gameDir"
        const val KEY_RAM = "defaultRamMb"
        const val KEY_RENDERER = "renderer"
        const val KEY_RUNTIME = "selectedRuntime"
        const val KEY_RUNTIME_REPO = "runtimeRepo"
        const val KEY_SNAPSHOTS = "showSnapshots"
    }
}
