package vn.malian.launcher.util

import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

object Files {

    fun sha1(file: File): String {
        val md = MessageDigest.getInstance("SHA-1")
        FileInputStream(file).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    fun deleteRecursive(f: File) {
        if (f.isDirectory) f.listFiles()?.forEach { deleteRecursive(it) }
        f.delete()
    }

    /** Giải nén zip, bỏ qua entry bị filter loại (mặc định bỏ META-INF). */
    fun unzip(zip: File, destDir: File, filter: (String) -> Boolean = { !it.startsWith("META-INF") }) {
        destDir.mkdirs()
        ZipFile(zip).use { z ->
            val entries = z.entries()
            while (entries.hasMoreElements()) {
                val e = entries.nextElement()
                if (!filter(e.name)) continue
                val out = File(destDir, e.name)
                if (e.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    z.getInputStream(e).use { input ->
                        out.outputStream().use { input.copyTo(it) }
                    }
                }
            }
        }
    }

    fun copyStream(input: InputStream, out: File) {
        out.parentFile?.mkdirs()
        input.use { i -> out.outputStream().use { o -> i.copyTo(o) } }
    }
}
