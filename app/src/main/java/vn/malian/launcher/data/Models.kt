package vn.malian.launcher.data

import java.util.UUID

enum class AccountType { MICROSOFT, OFFLINE }

data class Account(
    val id: String,
    val type: AccountType,
    val username: String,
    val uuid: String,
    val accessToken: String,
    val refreshToken: String,
    /** epoch ms mà accessToken Minecraft hết hạn; 0 = không hết hạn (offline) */
    val expiresAt: Long
)

data class Instance(
    val id: String,
    var name: String,
    var versionId: String,
    var maxRamMb: Int,
    var minRamMb: Int,
    var jvmArgs: String,
    var gameArgs: String,
    var createdAt: Long
) {
    companion object {
        fun create(versionId: String, name: String, ramMb: Int): Instance = Instance(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { "Minecraft $versionId" },
            versionId = versionId,
            maxRamMb = ramMb,
            minRamMb = 512,
            jvmArgs = "",
            gameArgs = "",
            createdAt = System.currentTimeMillis()
        )
    }
}

data class Settings(
    var gameDir: String,
    var defaultRamMb: Int,
    var renderer: String,          // auto | gl4es | virgl | zink
    var selectedRuntime: String,   // id runtime, rỗng = tự chọn
    var runtimeRepo: String,       // GitHub repo chứa OpenJDK builds cho Android
    var showSnapshots: Boolean
) {
    companion object {
        const val DEFAULT_RUNTIME_REPO = "PojavLauncherTeam/android-openjdk-build-multiarch"
    }
}
