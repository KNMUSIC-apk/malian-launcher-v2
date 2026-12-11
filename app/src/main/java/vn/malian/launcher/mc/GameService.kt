package vn.malian.launcher.mc

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.Process
import androidx.core.app.NotificationCompat
import vn.malian.launcher.MalianApp
import vn.malian.launcher.R
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import kotlin.system.exitProcess

/**
 * Service chạy trong process riêng (:game) — chứa JVM của Minecraft.
 * Tách process để: (1) JVM nhận heap riêng, (2) dừng game = kill process :game
 * mà không ảnh hưởng UI launcher. Log JVM được bơm ra file để UI đọc.
 */
class GameService : Service() {

    companion object {
        const val ACTION_START = "vn.malian.launcher.action.START_GAME"
        const val ACTION_STOP = "vn.malian.launcher.action.STOP_GAME"

        fun runningFlag(context: Context): File =
            File(context.filesDir, "game.running")

        fun logFile(context: Context): File =
            File(context.filesDir, "logs/game.log")

        fun isRunning(context: Context): Boolean = runningFlag(context).exists()

        fun start(context: Context, spec: Bundle) {
            val i = Intent(context, GameService::class.java)
                .setAction(ACTION_START)
                .putExtra("spec", spec)
            context.startForegroundService(i)
        }

        fun stop(context: Context) {
            val i = Intent(context, GameService::class.java).setAction(ACTION_STOP)
            context.startService(i)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                // Kill nguyên process :game → JVM và mọi thread native đều dừng
                Process.killProcess(Process.myPid())
                exitProcess(0)
            }
            ACTION_START -> {
                val spec = intent.getBundleExtra("spec")
                if (spec != null && !isRunning(this)) {
                    goForeground()
                    runningFlag(this).writeText(Process.myPid().toString())
                    logFile(this).apply {
                        parentFile?.mkdirs()
                        writeText("")
                    }
                    startGame(spec)
                }
            }
        }
        return START_STICKY
    }

    private fun goForeground() {
        val openApp = PendingIntent.getActivity(
            this, 0,
            packageManager.getLaunchIntentForPackage(packageName),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n: Notification = NotificationCompat.Builder(this, MalianApp.CHANNEL_GAME)
            .setContentTitle("Malian Launcher")
            .setContentText("Minecraft đang chạy")
            .setSmallIcon(R.drawable.ic_play)
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    private fun startGame(spec: Bundle) {
        // Thread đọc log từ pipe của JVM → file
        Thread({
            var fd = -1
            repeat(100) {
                fd = JreRuntime.nativeGetLogFd()
                if (fd >= 0) return@repeat
                Thread.sleep(100)
            }
            if (fd < 0) return@Thread
            try {
                val pfd = ParcelFileDescriptor.fromFd(fd)
                val reader = BufferedReader(InputStreamReader(FileInputStream(pfd.fileDescriptor)))
                while (true) {
                    val line = reader.readLine() ?: break
                    appendLog(line)
                }
            } catch (_: Throwable) {
            }
        }, "malian-log-pump").apply { isDaemon = true; start() }

        // Thread chạy JVM — chặn tới khi game thoát
        Thread({
            val rc = try {
                // Biến môi trường phải set TRONG process :game, trước khi tạo JVM
                spec.getStringArrayList("env")?.forEach { line ->
                    val eq = line.indexOf('=')
                    if (eq > 0) {
                        try {
                            android.system.Os.setenv(
                                line.substring(0, eq), line.substring(eq + 1), true
                            )
                        } catch (_: Throwable) {
                        }
                    }
                }
                JreRuntime.nativeStart(
                    spec.getString("jreDir")!!,
                    spec.getStringArrayList("vmArgs")!!.toTypedArray(),
                    spec.getString("mainClass")!!.replace('.', '/'),
                    spec.getStringArrayList("gameArgs")!!.toTypedArray(),
                    spec.getString("workDir")!!
                )
            } catch (t: Throwable) {
                appendLog("[Malian] Lỗi JVM: ${t.message}")
                -1
            }
            appendLog("[Malian] Game đã thoát (mã $rc)")
            runningFlag(this).delete()
            stopSelf()
        }, "malian-jvm").apply { start() }
    }

    @Synchronized
    private fun appendLog(line: String) {
        try {
            FileOutputStream(logFile(this), true).bufferedWriter().use {
                it.append(line)
                it.append('\n')
            }
        } catch (_: Throwable) {
        }
    }
}
