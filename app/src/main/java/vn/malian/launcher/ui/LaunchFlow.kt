package vn.malian.launcher.ui

import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import vn.malian.launcher.MainActivity
import vn.malian.launcher.data.Instance
import vn.malian.launcher.mc.GameLauncher
import vn.malian.launcher.mc.VersionDownloader

/** Luồng nhấn Play: dialog tiến trình → tải game → khởi động → mở Console. */
object LaunchFlow {

    fun launch(fragment: Fragment, instance: Instance) {
        val ctx = fragment.requireContext()
        val dp = ctx.resources.displayMetrics.density

        val txt = TextView(ctx).apply { text = "Đang chuẩn bị..." }
        val bar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            isIndeterminate = true
        }
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val p = (20 * dp).toInt()
            setPadding(p, p / 2, p, 0)
            addView(txt)
            addView(
                bar,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = (12 * dp).toInt() }
            )
        }

        val dialog = AlertDialog.Builder(ctx)
            .setTitle(instance.name)
            .setView(layout)
            .setCancelable(false)
            .setNegativeButton("Ẩn", null)
            .create()
        dialog.show()

        val appCtx = ctx.applicationContext
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            val progress = object : VersionDownloader.Progress {
                override fun onStage(stage: String) {
                    txt.post { txt.text = stage; bar.isIndeterminate = true }
                }

                override fun onItem(done: Int, total: Int, label: String) {
                    txt.post {
                        bar.isIndeterminate = false
                        bar.max = total.coerceAtLeast(1)
                        bar.progress = done
                        txt.text = "Tải $done/$total file"
                    }
                }
            }
            try {
                GameLauncher(appCtx).launch(instance, progress)
                dialog.dismiss()
                Toast.makeText(ctx, "Minecraft đang khởi động...", Toast.LENGTH_LONG).show()
                (fragment.activity as? MainActivity)?.openConsole()
            } catch (e: Exception) {
                dialog.dismiss()
                AlertDialog.Builder(ctx)
                    .setTitle("Không thể khởi động")
                    .setMessage(e.message ?: e.toString())
                    .setPositiveButton("OK", null)
                    .show()
            }
        }
    }
}
