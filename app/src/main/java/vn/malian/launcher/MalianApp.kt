package vn.malian.launcher

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import java.io.File

class MalianApp : Application() {

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_GAME, "Game đang chạy", NotificationManager.IMPORTANCE_LOW)
        )
    }

    companion object {
        const val CHANNEL_GAME = "game"

        /** Thư mục game mặc định: bộ nhớ ngoài riêng của app (không cần xin quyền). */
        fun defaultGameDir(context: Context): File {
            val base = context.getExternalFilesDir(null) ?: context.filesDir
            return File(base, "game")
        }
    }
}
