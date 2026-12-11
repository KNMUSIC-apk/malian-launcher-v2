package vn.malian.launcher.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class InstanceStore(private val context: Context) {

    private val file: File get() = File(context.filesDir, "instances.json")

    @Synchronized
    fun list(): List<Instance> {
        if (!file.isFile) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length())
                .map { fromJson(arr.getJSONObject(it)) }
                .sortedByDescending { it.createdAt }
        } catch (e: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun save(instance: Instance) {
        persist(list().filterNot { it.id == instance.id } + instance)
    }

    @Synchronized
    fun delete(id: String) {
        persist(list().filter { it.id != id })
    }

    fun find(id: String): Instance? = list().firstOrNull { it.id == id }

    private fun persist(instances: List<Instance>) {
        val arr = JSONArray()
        instances.forEach { arr.put(toJson(it)) }
        file.writeText(arr.toString())
    }

    private fun toJson(i: Instance) = JSONObject().apply {
        put("id", i.id)
        put("name", i.name)
        put("versionId", i.versionId)
        put("maxRamMb", i.maxRamMb)
        put("minRamMb", i.minRamMb)
        put("jvmArgs", i.jvmArgs)
        put("gameArgs", i.gameArgs)
        put("createdAt", i.createdAt)
    }

    private fun fromJson(o: JSONObject) = Instance(
        id = o.getString("id"),
        name = o.getString("name"),
        versionId = o.getString("versionId"),
        maxRamMb = o.optInt("maxRamMb", 3072),
        minRamMb = o.optInt("minRamMb", 512),
        jvmArgs = o.optString("jvmArgs"),
        gameArgs = o.optString("gameArgs"),
        createdAt = o.optLong("createdAt")
    )
}
