package vn.malian.launcher.auth

import org.json.JSONObject
import vn.malian.launcher.data.Account
import vn.malian.launcher.data.AccountType
import vn.malian.launcher.net.Http
import java.io.IOException

/**
 * Đăng nhập Microsoft bằng Device Code Flow (chuẩn cho thiết bị/console):
 *   login.microsoftonline.com (device code + poll token)
 *   → user.auth.xboxlive.com (XBL)
 *   → xsts.auth.xboxlive.com (XSTS)
 *   → api.minecraftservices.com (Minecraft token + kiểm tra sở hữu + profile)
 */
object MicrosoftAuth {

    // Client ID công khai của cộng đồng Minecraft launcher (dùng được ngay).
    // Khi phát hành chính thức nên đăng ký Azure AD app riêng với scope dưới.
    const val CLIENT_ID = "00000000402b5328"
    private const val SCOPE = "XboxLive.signin offline_access"
    private const val DEVICE_CODE_URL =
        "https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode"
    private const val TOKEN_URL =
        "https://login.microsoftonline.com/consumers/oauth2/v2.0/token"

    class AuthCancelled : IOException("Đã hủy đăng nhập")

    data class DeviceCode(
        val userCode: String,
        val deviceCode: String,
        val verificationUri: String,
        val intervalSec: Int,
        val expiresInSec: Int
    )

    data class MinecraftSession(
        val mcToken: String,
        val uuid: String,
        val username: String,
        val expiresAt: Long
    )

    fun requestDeviceCode(): DeviceCode {
        val r = Http.postFormJson(
            DEVICE_CODE_URL,
            mapOf("client_id" to CLIENT_ID, "scope" to SCOPE)
        )
        return DeviceCode(
            userCode = r.getString("user_code"),
            deviceCode = r.getString("device_code"),
            verificationUri = r.getString("verification_uri"),
            intervalSec = r.optInt("interval", 5),
            expiresInSec = r.optInt("expires_in", 900)
        )
    }

    /** Chặn tới khi user nhập mã trên trình duyệt. Trả về (accessToken, refreshToken) MS. */
    fun pollForToken(dc: DeviceCode, isCancelled: () -> Boolean): Pair<String, String> {
        val deadline = System.currentTimeMillis() + dc.expiresInSec * 1000L
        var interval = dc.intervalSec.coerceAtLeast(3) * 1000L
        while (System.currentTimeMillis() < deadline) {
            if (isCancelled()) throw AuthCancelled()
            try {
                val r = Http.postFormJson(
                    TOKEN_URL,
                    mapOf(
                        "grant_type" to "urn:ietf:params:oauth:grant-type:device_code",
                        "client_id" to CLIENT_ID,
                        "device_code" to dc.deviceCode
                    )
                )
                return r.getString("access_token") to r.optString("refresh_token")
            } catch (e: Http.HttpError) {
                val err = try {
                    JSONObject(e.body).optString("error")
                } catch (_: Exception) {
                    ""
                }
                when (err) {
                    "authorization_pending" -> Unit
                    "slow_down" -> interval += 5000
                    "expired_token" -> throw IOException("Mã đăng nhập đã hết hạn, hãy thử lại")
                    "authorization_declined" -> throw IOException("Bạn đã từ chối đăng nhập")
                    else -> throw IOException("Lỗi đăng nhập Microsoft: $err")
                }
            }
            Thread.sleep(interval)
        }
        throw IOException("Hết thời gian chờ đăng nhập")
    }

    /** Làm mới Microsoft access token từ refresh token đã lưu. */
    fun refresh(msRefreshToken: String): Pair<String, String> {
        val r = Http.postFormJson(
            TOKEN_URL,
            mapOf(
                "grant_type" to "refresh_token",
                "client_id" to CLIENT_ID,
                "refresh_token" to msRefreshToken,
                "scope" to SCOPE
            )
        )
        return r.getString("access_token") to r.optString("refresh_token", msRefreshToken)
    }

    /** Đổi Microsoft access token → Minecraft session (token + profile). */
    fun loginMinecraft(msAccessToken: String): MinecraftSession {
        // 1. Xbox Live
        val xbl = JSONObject(
            Http.postJson(
                "https://user.auth.xboxlive.com/user/authenticate",
                JSONObject().apply {
                    put("Properties", JSONObject().apply {
                        put("AuthMethod", "RPS")
                        put("SiteName", "user.auth.xboxlive.com")
                        put("RpsTicket", "d=$msAccessToken")
                    })
                    put("RelyingParty", "http://auth.xboxlive.com")
                    put("TokenType", "JWT")
                }
            )
        )
        val xblToken = xbl.getString("Token")

        // 2. XSTS
        val xstsBody = JSONObject().apply {
            put("Properties", JSONObject().apply {
                put("SandboxId", "RETAIL")
                put("UserTokens", org.json.JSONArray().put(xblToken))
            })
            put("RelyingParty", "rp://api.minecraftservices.com/")
            put("TokenType", "JWT")
        }
        val xsts = try {
            JSONObject(Http.postJson("https://xsts.auth.xboxlive.com/xsts/authorize", xstsBody))
        } catch (e: Http.HttpError) {
            val xerr = try {
                JSONObject(e.body).optLong("XErr", 0)
            } catch (_: Exception) {
                0L
            }
            throw IOException(
                when (xerr) {
                    2148916233L -> "Tài khoản chưa có hồ sơ Xbox — hãy đăng nhập xbox.com một lần rồi thử lại"
                    2148916235L -> "Xbox Live không khả dụng ở quốc gia của tài khoản này"
                    2148916238L -> "Tài khoản trẻ em cần được thêm vào nhóm gia đình Microsoft"
                    else -> "Xbox XSTS từ chối (XErr=$xerr)"
                }
            )
        }
        val xstsToken = xsts.getString("Token")
        val uhs = xsts.getJSONObject("DisplayClaims")
            .getJSONArray("xui").getJSONObject(0).getString("uhs")

        // 3. Minecraft token
        val mc = JSONObject(
            Http.postJson(
                "https://api.minecraftservices.com/authentication/login_with_xbox",
                JSONObject().put("identityToken", "XBL3.0 x=$uhs;$xstsToken")
            )
        )
        val mcToken = mc.getString("access_token")
        val expiresIn = mc.optLong("expires_in", 86400)
        val bearer = mapOf("Authorization" to "Bearer $mcToken")

        // 4. Kiểm tra sở hữu game
        val ent = Http.getJson("https://api.minecraftservices.com/entitlements/mcstore", bearer)
        val items = ent.optJSONArray("items")
        var owned = false
        if (items != null) {
            for (i in 0 until items.length()) {
                val name = items.getJSONObject(i).optString("name")
                if (name == "product_minecraft" || name == "game_minecraft") owned = true
            }
        }
        if (!owned) throw IOException("Tài khoản này chưa sở hữu Minecraft Java Edition")

        // 5. Profile
        val profile = Http.getJson("https://api.minecraftservices.com/minecraft/profile", bearer)
        return MinecraftSession(
            mcToken = mcToken,
            uuid = profile.getString("id"),
            username = profile.getString("name"),
            expiresAt = System.currentTimeMillis() + expiresIn * 1000L
        )
    }

    /** Tạo bản ghi Account từ session + refresh token của Microsoft. */
    fun toAccount(session: MinecraftSession, msRefreshToken: String): Account = Account(
        id = "msa:${session.uuid}",
        type = AccountType.MICROSOFT,
        username = session.username,
        uuid = session.uuid,
        accessToken = session.mcToken,
        refreshToken = msRefreshToken,
        expiresAt = session.expiresAt
    )
}
