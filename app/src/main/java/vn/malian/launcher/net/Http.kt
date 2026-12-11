package vn.malian.launcher.net

import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import vn.malian.launcher.util.Files

/** HTTP client tối giản trên HttpURLConnection — đồng bộ, gọi từ Dispatchers.IO. */
object Http {

    private const val UA = "MalianLauncher/2.0 (Android)"

    class HttpError(val code: Int, url: String, val body: String) :
        IOException("HTTP $code khi gọi $url")

    fun get(url: String, headers: Map<String, String> = emptyMap()): String =
        request("GET", url, headers, null)

    fun getJson(url: String, headers: Map<String, String> = emptyMap()): JSONObject =
        JSONObject(get(url, headers))

    fun postJson(url: String, body: JSONObject, headers: Map<String, String> = emptyMap()): String =
        request(
            "POST", url,
            headers + ("Content-Type" to "application/json"),
            body.toString().toByteArray(Charsets.UTF_8)
        )

    fun postForm(url: String, fields: Map<String, String>): String {
        val encoded = fields.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        return request(
            "POST", url,
            mapOf("Content-Type" to "application/x-www-form-urlencoded"),
            encoded.toByteArray(Charsets.UTF_8)
        )
    }

    fun postFormJson(url: String, fields: Map<String, String>): JSONObject =
        JSONObject(postForm(url, fields))

    private fun request(
        method: String,
        url: String,
        headers: Map<String, String>,
        body: ByteArray?
    ): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 30000
            requestMethod = method
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept", "application/json")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                outputStream.use { it.write(body) }
            }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.readBytes()?.toString(Charsets.UTF_8) ?: ""
        conn.disconnect()
        if (code !in 200..299) throw HttpError(code, url, text)
        return text
    }

    /**
     * Tải file với kiểm tra SHA-1. Nếu file đã tồn tại và khớp hash thì bỏ qua.
     * Tải ra file .part rồi rename để tránh file dở dang.
     */
    fun download(
        url: String,
        dest: File,
        expectedSha1: String?,
        onBytes: (done: Long, total: Long) -> Unit = { _, _ -> }
    ) {
        if (expectedSha1 != null && dest.isFile && Files.sha1(dest) == expectedSha1) {
            onBytes(dest.length(), dest.length())
            return
        }
        dest.parentFile?.mkdirs()
        val tmp = File(dest.parentFile, dest.name + ".part")
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 60000
            setRequestProperty("User-Agent", UA)
        }
        val code = conn.responseCode
        if (code !in 200..299) {
            conn.disconnect()
            throw HttpError(code, url, "")
        }
        val total = conn.contentLengthLong
        conn.inputStream.use { input ->
            tmp.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    onBytes(done, total)
                }
            }
        }
        conn.disconnect()
        if (expectedSha1 != null) {
            val actual = Files.sha1(tmp)
            if (actual != expectedSha1) {
                tmp.delete()
                throw IOException("SHA-1 không khớp cho ${dest.name} (cần $expectedSha1, có $actual)")
            }
        }
        if (dest.exists()) dest.delete()
        if (!tmp.renameTo(dest)) throw IOException("Không thể ghi ${dest.absolutePath}")
    }
}
