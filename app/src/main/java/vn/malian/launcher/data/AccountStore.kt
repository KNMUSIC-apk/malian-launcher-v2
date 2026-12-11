package vn.malian.launcher.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Lưu danh sách tài khoản vào file JSON trong bộ nhớ riêng của app. */
class AccountStore(private val context: Context) {

    private val file: File get() = File(context.filesDir, "accounts.json")
    private val prefs get() = context.getSharedPreferences("malian", Context.MODE_PRIVATE)

    @Synchronized
    fun list(): List<Account> {
        if (!file.isFile) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun save(account: Account) {
        val all = list().filterNot { it.id == account.id } + account
        persist(all)
        if (prefs.getString("activeAccount", null) == null) setActive(account.id)
    }

    @Synchronized
    fun remove(id: String) {
        persist(list().filterNot { it.id == id })
        if (prefs.getString("activeAccount", null) == id) setActive(null)
    }

    fun active(): Account? {
        val id = prefs.getString("activeAccount", null) ?: return null
        return list().firstOrNull { it.id == id }
    }

    fun setActive(id: String?) {
        prefs.edit().putString("activeAccount", id).apply()
    }

    private fun persist(accounts: List<Account>) {
        val arr = JSONArray()
        accounts.forEach { arr.put(toJson(it)) }
        file.writeText(arr.toString())
    }

    private fun toJson(a: Account) = JSONObject().apply {
        put("id", a.id)
        put("type", a.type.name)
        put("username", a.username)
        put("uuid", a.uuid)
        put("accessToken", a.accessToken)
        put("refreshToken", a.refreshToken)
        put("expiresAt", a.expiresAt)
    }

    private fun fromJson(o: JSONObject) = Account(
        id = o.getString("id"),
        type = AccountType.valueOf(o.getString("type")),
        username = o.getString("username"),
        uuid = o.getString("uuid"),
        accessToken = o.optString("accessToken"),
        refreshToken = o.optString("refreshToken"),
        expiresAt = o.optLong("expiresAt")
    )
}
