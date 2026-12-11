package vn.malian.launcher.auth

import vn.malian.launcher.data.Account
import vn.malian.launcher.data.AccountType
import java.security.MessageDigest

/** Tài khoản offline (không cần Microsoft) — UUID v3 từ MD5("OfflinePlayer:<tên>"),
 *  đúng chuẩn server Minecraft dùng cho người chơi offline. */
object OfflineAuth {

    fun create(username: String): Account {
        val name = username.trim()
        require(name.matches(Regex("^[A-Za-z0-9_]{3,16}$"))) {
            "Tên phải dài 3–16 ký tự, chỉ gồm chữ, số và dấu gạch dưới"
        }
        val md = MessageDigest.getInstance("MD5")
            .digest("OfflinePlayer:$name".toByteArray(Charsets.UTF_8))
        md[6] = (md[6].toInt() and 0x0f or 0x30).toByte() // version 3
        md[8] = (md[8].toInt() and 0x3f or 0x80).toByte() // variant IETF
        val hex = md.joinToString("") { "%02x".format(it.toInt() and 0xff) }
        val uuid = buildString {
            append(hex, 0, 8); append('-')
            append(hex, 8, 12); append('-')
            append(hex, 12, 16); append('-')
            append(hex, 16, 20); append('-')
            append(hex, 20, 32)
        }
        return Account(
            id = "offline:$name",
            type = AccountType.OFFLINE,
            username = name,
            uuid = uuid,
            accessToken = "0",
            refreshToken = "",
            expiresAt = 0
        )
    }
}
