package vn.malian.launcher.mc

import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

/**
 * Đánh giá "rules" trong version json của Mojang.
 * Android được coi là Linux (cùng gốc kernel), natives lấy theo nhánh "linux".
 */
object Rules {

    private val osName = "linux"

    val arch: String
        get() = when (Build.SUPPORTED_ABIS.firstOrNull()) {
            "arm64-v8a" -> "aarch64"
            "armeabi-v7a", "armeabi" -> "arm"
            "x86_64" -> "x86_64"
            else -> "x86"
        }

    fun isAllowed(rules: JSONArray?): Boolean {
        if (rules == null || rules.length() == 0) return true
        var result = true
        for (i in 0 until rules.length()) {
            val rule = rules.getJSONObject(i)
            if (matches(rule.optJSONObject("os"))) {
                result = rule.optString("action", "allow") == "allow"
            }
        }
        return result
    }

    private fun matches(os: JSONObject?): Boolean {
        os ?: return true
        val name = os.optString("name")
        if (name.isNotEmpty() && name != osName) return false
        val a = os.optString("arch")
        if (a.isNotEmpty() && a != arch) return false
        // os.version là regex cho kernel desktop — bỏ qua trên Android
        return true
    }
}
