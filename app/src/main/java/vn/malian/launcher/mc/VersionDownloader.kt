package vn.malian.launcher.mc

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import vn.malian.launcher.net.Http
import vn.malian.launcher.util.Files
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

/**
 * Tải đầy đủ một phiên bản Minecraft: version json, client jar, thư viện,
 * natives và assets — tất cả kiểm tra SHA-1. File đã đúng hash sẽ bỏ qua.
 */
class VersionDownloader(private val gameDir: File) {

    interface Progress {
        fun onStage(stage: String)
        fun onItem(done: Int, total: Int, label: String)
    }

    data class Prepared(
        val versionId: String,
        val mainClass: String,
        val classpath: List<String>,
        val clientJar: File,
        val nativesDir: File,
        val assetsDir: File,
        val assetIndexId: String,
        val versionJson: JSONObject,
        val javaMajor: Int,
        val logConfig: File?
    )

    suspend fun prepare(versionId: String, progress: Progress): Prepared =
        withContext(Dispatchers.IO) {
            val entry = VersionManifest.entry(versionId)
                ?: throw IOException("Không tìm thấy phiên bản $versionId")

            // 1. Version json (immutable — cache được)
            progress.onStage("Đọc thông tin phiên bản $versionId")
            val versionDir = File(gameDir, "versions/$versionId").apply { mkdirs() }
            val jsonFile = File(versionDir, "$versionId.json")
            if (!jsonFile.isFile) jsonFile.writeText(Http.get(entry.url))
            val json = JSONObject(jsonFile.readText())

            // 2. Client jar
            progress.onStage("Tải client $versionId")
            val clientJar = File(versionDir, "$versionId.jar")
            val clientDl = json.getJSONObject("downloads").getJSONObject("client")
            Http.download(clientDl.getString("url"), clientJar, clientDl.getString("sha1")) { _, _ -> }

            // 3. Libraries + natives
            val libsDir = File(gameDir, "libraries").apply { mkdirs() }
            val nativesDir = File(versionDir, "natives").apply { mkdirs() }
            val classpath = ArrayList<String>()
            val nativeJars = ArrayList<File>()
            val libs = json.getJSONArray("libraries")
            for (i in 0 until libs.length()) {
                val lib = libs.getJSONObject(i)
                if (!Rules.isAllowed(lib.optJSONArray("rules"))) continue
                val downloads = lib.optJSONObject("downloads") ?: continue
                val name = lib.optString("name")

                val artifact = downloads.optJSONObject("artifact")
                if (artifact != null) {
                    val f = File(libsDir, artifact.getString("path"))
                    Http.download(artifact.getString("url"), f, artifact.optString("sha1")) { _, _ -> }
                    classpath.add(f.absolutePath)
                }

                val natives = lib.optJSONObject("natives")
                if (natives != null) {
                    var key = natives.optString("linux")
                    if (key.isNotEmpty()) {
                        key = key.replace("\${arch}", if (Rules.arch == "aarch64") "64" else "32")
                        val classifier = downloads.optJSONObject("classifiers")?.optJSONObject(key)
                        if (classifier != null) {
                            val f = File(libsDir, classifier.getString("path"))
                            Http.download(classifier.getString("url"), f, classifier.optString("sha1")) { _, _ -> }
                            nativeJars.add(f)
                        }
                    }
                }
                if (i % 8 == 0) progress.onItem(i, libs.length(), name)
            }

            // 4. Giải nén natives (lưu ý: natives Linux x86 của Mojang không chạy
            //    trên ARM — bản LWJGL dành cho Android trong runtime pack sẽ
            //    được ưu tiên nạp trước, xem GameLauncher)
            progress.onStage("Giải nén natives")
            nativeJars.forEach { Files.unzip(it, nativesDir) }

            // 5. Assets
            val assetsDir = File(gameDir, "assets").apply { mkdirs() }
            val assetIndexInfo = json.getJSONObject("assetIndex")
            val assetIndexId = assetIndexInfo.getString("id")
            val indexFile = File(assetsDir, "indexes/$assetIndexId.json")
            Http.download(assetIndexInfo.getString("url"), indexFile, assetIndexInfo.getString("sha1")) { _, _ -> }
            val indexJson = JSONObject(indexFile.readText())
            val objects = indexJson.getJSONObject("objects")
            val keys = objects.keys().asSequence().toList()
            val objectsDir = File(assetsDir, "objects")
            val virtual = indexJson.optBoolean("virtual", false)
            val virtualDir = File(assetsDir, "virtual/legacy")

            progress.onStage("Tải resources (${keys.size} files)")
            val done = AtomicInteger(0)
            coroutineScope {
                val workers = 8
                val chunkSize = (keys.size / workers).coerceAtLeast(1)
                keys.chunked(chunkSize).map { chunk ->
                    async(Dispatchers.IO) {
                        for (key in chunk) {
                            val obj = objects.getJSONObject(key)
                            val hash = obj.getString("hash")
                            val prefix = hash.substring(0, 2)
                            val f = File(objectsDir, "$prefix/$hash")
                            Http.download(
                                "https://resources.download.minecraft.net/$prefix/$hash",
                                f, hash
                            ) { _, _ -> }
                            if (virtual) {
                                val vf = File(virtualDir, key)
                                if (!vf.isFile) f.copyTo(vf.apply { parentFile?.mkdirs() })
                            }
                            val d = done.incrementAndGet()
                            if (d % 25 == 0 || d == keys.size) progress.onItem(d, keys.size, key)
                        }
                    }
                }.awaitAll()
            }
            progress.onItem(keys.size, keys.size, "resources")

            // 6. Log4j config (nếu có) — giúp log game hiện đầy đủ trên console
            var logConfig: File? = null
            val logFile = json.optJSONObject("logging")
                ?.optJSONObject("client")
                ?.optJSONObject("file")
            if (logFile != null) {
                val lf = File(assetsDir, "log_configs/${logFile.getString("id")}")
                Http.download(logFile.getString("url"), lf, logFile.optString("sha1")) { _, _ -> }
                logConfig = lf
            }

            val javaMajor = json.optJSONObject("javaVersion")?.optInt("majorVersion") ?: 8
            Prepared(
                versionId = versionId,
                mainClass = json.getString("mainClass"),
                classpath = classpath,
                clientJar = clientJar,
                nativesDir = nativesDir,
                assetsDir = assetsDir,
                assetIndexId = assetIndexId,
                versionJson = json,
                javaMajor = javaMajor,
                logConfig = logConfig
            )
        }
}
