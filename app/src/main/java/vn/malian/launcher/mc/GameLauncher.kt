package vn.malian.launcher.mc

import android.content.Context
import android.os.Build
import android.os.Bundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import vn.malian.launcher.auth.MicrosoftAuth
import vn.malian.launcher.data.Account
import vn.malian.launcher.data.AccountStore
import vn.malian.launcher.data.AccountType
import vn.malian.launcher.data.Instance
import vn.malian.launcher.data.Settings
import vn.malian.launcher.data.SettingsStore
import java.io.File
import java.io.IOException

/**
 * Ghép mọi mảnh: tài khoản (refresh token nếu cần) → tải version →
 * chọn runtime → dựng JVM args/game args chuẩn Mojang → khởi động GameService.
 */
class GameLauncher(private val context: Context) {

    private val accountStore = AccountStore(context)
    private val settingsStore = SettingsStore(context)

    suspend fun launch(instance: Instance, progress: VersionDownloader.Progress) {
        val settings = settingsStore.get()
        val account = accountStore.active()
            ?: throw IOException("Chưa đăng nhập — vào mục Tài khoản để đăng nhập")

        // Làm mới token Microsoft nếu sắp hết hạn
        val acc = if (account.type == AccountType.MICROSOFT) ensureFresh(account) else account

        val gameDir = File(settings.gameDir).apply { mkdirs() }
        val prepared = VersionDownloader(gameDir).prepare(instance.versionId, progress)

        progress.onStage("Chọn Java runtime (cần Java ${prepared.javaMajor})")
        val runtime = RuntimeInstaller(context).pick(settings.selectedRuntime, prepared.javaMajor)
            ?: throw IOException(
                "Chưa cài Java runtime (cần Java ${prepared.javaMajor}). " +
                        "Vào Cài đặt → Java runtime để tải hoặc nhập từ file."
            )

        val instanceDir = File(gameDir, "instances/${instance.id}").apply { mkdirs() }

        val vmArgs = buildVmArgs(instance, prepared, runtime, settings)
        val gameArgs = buildGameArgs(acc, instance, prepared, instanceDir)
        val env = buildEnv(runtime, instanceDir)

        val spec = Bundle().apply {
            putString("jreDir", runtime.dir.absolutePath)
            putStringArrayList("vmArgs", ArrayList(vmArgs))
            putString("mainClass", prepared.mainClass)
            putStringArrayList("gameArgs", ArrayList(gameArgs))
            putString("workDir", instanceDir.absolutePath)
            putStringArrayList("env", ArrayList(env))
        }
        progress.onStage("Khởi động Minecraft ${prepared.versionId}...")
        GameService.start(context, spec)
    }

    private suspend fun ensureFresh(account: Account): Account = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (account.expiresAt - now > 60_000) return@withContext account
        if (account.refreshToken.isEmpty()) {
            throw IOException("Phiên Microsoft đã hết hạn — hãy đăng nhập lại")
        }
        try {
            val (msAccess, msRefresh) = MicrosoftAuth.refresh(account.refreshToken)
            val session = MicrosoftAuth.loginMinecraft(msAccess)
            val updated = MicrosoftAuth.toAccount(session, msRefresh)
            accountStore.save(updated)
            updated
        } catch (e: Exception) {
            throw IOException("Không làm mới được phiên Microsoft (${e.message}) — hãy đăng nhập lại")
        }
    }

    private fun buildVmArgs(
        instance: Instance,
        prepared: VersionDownloader.Prepared,
        runtime: RuntimeInstaller.InstalledRuntime,
        settings: Settings
    ): List<String> {
        val args = ArrayList<String>()
        args += "-Xmx${instance.maxRamMb}M"
        args += "-Xms${instance.minRamMb}M"
        args += "-Djava.awt.headless=true"
        args += "-Duser.home=${settings.gameDir}"
        args += "-Djava.io.tmpdir=${context.cacheDir.absolutePath}"
        args += "-Dos.name=Linux"
        args += "-Dos.version=Android-${Build.VERSION.RELEASE}"
        args += "-Dminecraft.launcher.brand=MalianLauncher"
        args += "-Dminecraft.launcher.version=2.0.0"

        // Renderer gốc (nếu runtime pack có kèm thư mục renderer/ chứa .so —
        // ví dụ libgl4es_114.so) thì ưu tiên nạp cho LWJGL
        val rendererDir = File(runtime.dir, "renderer")
        val libPath = ArrayList<String>()
        libPath += prepared.nativesDir.absolutePath
        if (rendererDir.isDirectory) libPath += rendererDir.absolutePath
        args += "-Djava.library.path=${libPath.joinToString(":")}"
        args += "-Djna.boot.library.path=${prepared.nativesDir.absolutePath}"

        prepared.logConfig?.let { args += "-Dlog4j.configurationFile=${it.absolutePath}" }

        if (rendererDir.isDirectory) {
            val gl = rendererDir.listFiles()?.firstOrNull {
                it.name == "libGL.so" || it.name.startsWith("libgl4es")
            }
            if (gl != null) args += "-Dorg.lwjgl.opengl.libname=${gl.absolutePath}"
        }

        // Classpath: LWJGL dành cho Android trong runtime pack được ưu tiên nạp TRƯỚC
        // các jar vanilla (cùng class → classloader lấy bản đầu tiên)
        val lwjglOverride = File(runtime.dir, "lwjgl")
            .listFiles { f -> f.extension == "jar" }
            ?.sortedBy { it.name }
            ?.map { it.absolutePath }
            ?: emptyList()
        val cp = lwjglOverride + prepared.classpath + prepared.clientJar.absolutePath
        args += "-cp"
        args += cp.joinToString(File.pathSeparator)

        // JVM args tùy chỉnh của instance
        instance.jvmArgs.split(Regex("\\s+")).filter { it.isNotBlank() }.forEach { args += it }
        return args
    }

    private fun buildEnv(
        runtime: RuntimeInstaller.InstalledRuntime,
        instanceDir: File
    ): List<String> {
        val libDirs = ArrayList<String>()
        // Gom mọi thư mục chứa .so trong runtime (lib, lib/server, lib/jli, lib/<arch>...)
        fun collect(dir: File, depth: Int) {
            if (depth < 0 || !dir.isDirectory) return
            if (dir.listFiles()?.any { it.name.endsWith(".so") } == true) {
                libDirs += dir.absolutePath
            }
            dir.listFiles()?.filter { it.isDirectory }?.forEach { collect(it, depth - 1) }
        }
        collect(File(runtime.dir, "lib"), 2)
        val rendererDir = File(runtime.dir, "renderer")
        if (rendererDir.isDirectory) libDirs += rendererDir.absolutePath

        val env = ArrayList<String>()
        env += "LD_LIBRARY_PATH=${libDirs.joinToString(":")}"
        env += "PATH=${File(runtime.dir, "bin").absolutePath}:/system/bin"
        env += "HOME=${instanceDir.absolutePath}"
        env += "TMPDIR=${context.cacheDir.absolutePath}"
        env += "LIBGL_ES=2"
        return env
    }

    /** Dựng game args từ version json (format mới "arguments" hoặc legacy "minecraftArguments"). */
    private fun buildGameArgs(
        account: Account,
        instance: Instance,
        prepared: VersionDownloader.Prepared,
        instanceDir: File
    ): List<String> {
        val json = prepared.versionJson
        val placeholders = mapOf(
            "auth_player_name" to account.username,
            "version_name" to prepared.versionId,
            "game_directory" to instanceDir.absolutePath,
            "assets_root" to prepared.assetsDir.absolutePath,
            "assets_index_name" to prepared.assetIndexId,
            "auth_uuid" to account.uuid,
            "auth_access_token" to account.accessToken,
            "clientid" to "",
            "auth_xuid" to "",
            "user_type" to if (account.type == AccountType.MICROSOFT) "msa" else "legacy",
            "version_type" to json.optString("type", "release"),
            "auth_session" to account.accessToken,
            "game_assets" to File(prepared.assetsDir, "virtual/legacy").absolutePath
        )

        fun substitute(s: String): String =
            placeholders.entries.fold(s) { acc, (k, v) -> acc.replace("\${$k}", v) }

        val out = ArrayList<String>()
        val arguments = json.optJSONObject("arguments")
        if (arguments != null) {
            val game = arguments.optJSONArray("game") ?: JSONArray()
            for (i in 0 until game.length()) {
                when (val item = game.get(i)) {
                    is String -> out += substitute(item)
                    is JSONObject -> {
                        if (Rules.isAllowed(item.optJSONArray("rules"))) {
                            when (val value = item.opt("value")) {
                                is String -> out += substitute(value)
                                is JSONArray -> for (j in 0 until value.length()) {
                                    out += substitute(value.getString(j))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val legacy = json.optString("minecraftArguments")
            legacy.split(" ").filter { it.isNotBlank() }.forEach { out += substitute(it) }
        }

        instance.gameArgs.split(Regex("\\s+")).filter { it.isNotBlank() }.forEach { out += it }
        return out
    }
}
