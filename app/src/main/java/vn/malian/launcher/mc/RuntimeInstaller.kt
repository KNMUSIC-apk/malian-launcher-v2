package vn.malian.launcher.mc

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.json.JSONArray
import org.json.JSONObject
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import vn.malian.launcher.net.Http
import vn.malian.launcher.util.Files
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException

/**
 * Quản lý Java runtime cho Android (OpenJDK build cho ARM).
 * Android không có Java desktop, nên launcher tải một JRE tarball,
 * giải nén vào bộ nhớ riêng và dlopen() libjvm.so từ đó.
 *
 * Nguồn runtime mặc định là repo GitHub chứa OpenJDK builds cho Android
 * (đổi được trong Cài đặt). Cũng có thể nhập file .tar.xz/.tar.gz/.zip có sẵn.
 */
class RuntimeInstaller(private val context: Context) {

    data class InstalledRuntime(
        val id: String,
        val dir: File,
        val javaMajor: Int,
        val source: String
    )

    val runtimesDir: File
        get() = File(context.filesDir, "runtimes").apply { mkdirs() }

    /** Quét các runtime đã cài (thư mục có file meta runtime.json). */
    fun installed(): List<InstalledRuntime> {
        val dir = runtimesDir
        val out = ArrayList<InstalledRuntime>()
        dir.listFiles()?.filter { it.isDirectory }?.forEach { d ->
            val meta = File(d, "runtime.json")
            if (meta.isFile) {
                try {
                    val o = JSONObject(meta.readText())
                    out.add(
                        InstalledRuntime(
                            id = d.name,
                            dir = d,
                            javaMajor = o.optInt("javaMajor", 17),
                            source = o.optString("source")
                        )
                    )
                } catch (_: Exception) {
                }
            }
        }
        return out.sortedBy { it.javaMajor }
    }

    fun find(id: String): InstalledRuntime? = installed().firstOrNull { it.id == id }

    /** Chọn runtime phù hợp: ưu tiên id được chọn trong cài đặt, sau đó đúng major, rồi major >= yêu cầu. */
    fun pick(preferredId: String, javaMajor: Int): InstalledRuntime? {
        val all = installed()
        if (all.isEmpty()) return null
        if (preferredId.isNotEmpty()) all.firstOrNull { it.id == preferredId }?.let { return it }
        all.firstOrNull { it.javaMajor == javaMajor }?.let { return it }
        all.filter { it.javaMajor >= javaMajor }.minByOrNull { it.javaMajor }?.let { return it }
        return all.maxByOrNull { it.javaMajor }
    }

    fun delete(id: String) {
        find(id)?.let { Files.deleteRecursive(it.dir) }
    }

    /** Tìm và tải runtime mới nhất từ GitHub releases của repo cấu hình. */
    suspend fun installFromGitHub(
        repo: String,
        javaMajor: Int,
        onStage: (String) -> Unit,
        onBytes: (Long, Long) -> Unit
    ): InstalledRuntime = withContext(Dispatchers.IO) {
        onStage("Tìm runtime jre$javaMajor trên $repo...")
        val abi = Rules.arch // aarch64 | arm | x86_64
        val abiToken = when (abi) {
            "aarch64" -> "arm64"
            "arm" -> "arm"
            else -> "x86_64"
        }
        val releases = JSONArray(Http.get("https://api.github.com/repos/$repo/releases"))
        var url: String? = null
        var assetName = ""
        val available = ArrayList<String>()
        for (i in 0 until releases.length()) {
            val assets = releases.getJSONObject(i).optJSONArray("assets") ?: continue
            for (j in 0 until assets.length()) {
                val a = assets.getJSONObject(j)
                val name = a.getString("name")
                available.add(name)
                val n = name.lowercase()
                val matchesJava = n.contains("jre$javaMajor") || n.contains("jdk$javaMajor") ||
                        n.contains("jre-$javaMajor") || n.contains("jdk-$javaMajor")
                val matchesAbi = n.contains(abiToken)
                val isArchive = n.endsWith(".tar.xz") || n.endsWith(".tar.gz") || n.endsWith(".zip")
                if (url == null && matchesJava && matchesAbi && isArchive) {
                    url = a.getString("browser_download_url")
                    assetName = name
                }
            }
        }
        if (url == null) {
            throw IOException(
                "Không tìm thấy runtime jre$javaMajor-$abiToken trong $repo.\n" +
                        "Các file có sẵn: ${available.take(12).joinToString(", ")}"
            )
        }

        onStage("Tải $assetName")
        val archive = File(context.cacheDir, assetName)
        Http.download(url, archive, null, onBytes)

        onStage("Giải nén $assetName...")
        val rt = extractArchive(archive, idFromName(assetName), source = "$repo/$assetName")
        archive.delete()
        rt
    }

    /** Nhập runtime từ file người dùng chọn (SAF). */
    suspend fun importFromUri(uri: Uri): InstalledRuntime = withContext(Dispatchers.IO) {
        val name = queryDisplayName(uri) ?: "runtime-import.tar.xz"
        val tmp = File(context.cacheDir, name)
        context.contentResolver.openInputStream(uri)?.use { input ->
            Files.copyStream(input, tmp)
        } ?: throw IOException("Không đọc được file đã chọn")
        val rt = extractArchive(tmp, idFromName(name), source = "local:$name")
        tmp.delete()
        rt
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun idFromName(name: String): String {
        return name.removeSuffix(".tar.xz").removeSuffix(".tar.gz").removeSuffix(".zip")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
    }

    /** Giải nén archive và chuẩn hóa về runtimesDir/<id> (thư mục gốc chứa lib/). */
    private fun extractArchive(archive: File, id: String, source: String): InstalledRuntime {
        val tmpDir = File(context.cacheDir, "rt-extract-$id").apply {
            Files.deleteRecursive(this)
            mkdirs()
        }
        val lower = archive.name.lowercase()
        when {
            lower.endsWith(".zip") -> Files.unzip(archive, tmpDir) { true }
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> untarFile(archive, tmpDir, gz = true)
            else -> untarFile(archive, tmpDir, gz = false) // .tar.xz
        }
        val root = findJreRoot(tmpDir, 3)
            ?: run {
                Files.deleteRecursive(tmpDir)
                throw IOException("Archive không chứa Java runtime hợp lệ (thiếu lib/server/libjvm.so)")
            }
        val dest = File(runtimesDir, id)
        Files.deleteRecursive(dest)
        if (!root.renameTo(dest)) {
            root.copyRecursively(dest, overwrite = true)
            Files.deleteRecursive(tmpDir)
        } else {
            Files.deleteRecursive(tmpDir)
        }
        val major = detectJavaMajor(dest, id)
        File(dest, "runtime.json").writeText(
            JSONObject()
                .put("id", id)
                .put("javaMajor", major)
                .put("source", source)
                .toString()
        )
        return InstalledRuntime(id, dest, major, source)
    }

    private fun untarFile(archive: File, destDir: File, gz: Boolean) {
        val raw = BufferedInputStream(FileInputStream(archive))
        val decompressed = if (gz) GzipCompressorInputStream(raw) else XZCompressorInputStream(raw)
        TarArchiveInputStream(decompressed).use { tais ->
            while (true) {
                val entry = tais.nextTarEntry ?: break
                val out = File(destDir, entry.name)
                if (!out.canonicalPath.startsWith(destDir.canonicalPath)) continue // zip-slip guard
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    out.outputStream().use { tais.copyTo(it) }
                }
            }
        }
    }

    private fun findJreRoot(dir: File, depth: Int): File? {
        if (File(dir, "lib/server/libjvm.so").isFile) return dir
        val libDir = File(dir, "lib")
        if (libDir.isDirectory) {
            libDir.listFiles()?.forEach { sub ->
                if (File(sub, "server/libjvm.so").isFile) return dir
            }
        }
        if (depth <= 0) return null
        return dir.listFiles()?.firstNotNullOfOrNull { sub ->
            if (sub.isDirectory) findJreRoot(sub, depth - 1) else null
        }
    }

    private fun detectJavaMajor(root: File, fallbackName: String): Int {
        val release = File(root, "release")
        if (release.isFile) {
            val m = Regex("JAVA_VERSION=\"?([0-9]+)(?:\\.([0-9]+))?").find(release.readText())
            if (m != null) {
                val first = m.groupValues[1].toInt()
                return if (first == 1) m.groupValues[2].toIntOrNull() ?: 8 else first
            }
        }
        val m = Regex("(?:jre|jdk)[-]?(\\d+)", RegexOption.IGNORE_CASE).find(fallbackName)
        return m?.groupValues?.get(1)?.toIntOrNull() ?: 17
    }
}
