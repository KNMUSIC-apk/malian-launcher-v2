package vn.malian.launcher.mc

import org.json.JSONObject
import vn.malian.launcher.net.Http

/** Manifest toàn bộ phiên bản Minecraft từ máy chủ Mojang (piston-meta). */
object VersionManifest {

    const val URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"

    data class Entry(val id: String, val type: String, val url: String, val releaseTime: String)

    @Volatile
    private var cache: JSONObject? = null

    @Synchronized
    fun manifest(force: Boolean = false): JSONObject {
        if (force || cache == null) cache = Http.getJson(URL)
        return cache!!
    }

    fun latestRelease(): String = manifest().getJSONObject("latest").getString("release")

    fun entries(includeSnapshots: Boolean): List<Entry> {
        val arr = manifest().getJSONArray("versions")
        val out = ArrayList<Entry>(arr.length())
        for (i in 0 until arr.length()) {
            val v = arr.getJSONObject(i)
            val type = v.getString("type")
            if (!includeSnapshots && type != "release") continue
            out.add(
                Entry(
                    id = v.getString("id"),
                    type = type,
                    url = v.getString("url"),
                    releaseTime = v.optString("releaseTime")
                )
            )
        }
        return out
    }

    fun entry(id: String): Entry? = entries(includeSnapshots = true).firstOrNull { it.id == id }
}
