package com.example.threeking.ink

import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import java.io.File
import java.security.MessageDigest

/** 烘好的底图写到本地。分辨率、烘焙规则或城关变了，就重新烘焙。 */
object MapCache {
    const val REV = 1
    const val PNG_NAME = "map-wash.png"
    const val STAMP_NAME = "map-wash.stamp"
    private const val TMP_SUFFIX = ".tmp"

    fun folder(): File {
        val direct = File("saves")
        if (direct.exists() || direct.mkdirs()) return direct
        val parent = File("../saves")
        parent.mkdirs()
        return parent
    }

    fun stamp(sites: List<Site>): String {
        val raw = buildString {
            append(REV)
            append('|')
            append(InkBake.SIZE)
            for (site in sites) {
                append('|')
                append(site.id)
                append(',')
                append(site.x)
                append(',')
                append(site.y)
                append(',')
                append(site.kind.name)
                append(',')
                append(site.startForce ?: "")
                append(',')
                append(site.links.joinToString(","))
            }
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
    }

    fun ready(dir: File, stamp: String): Boolean {
        val png = File(dir, PNG_NAME)
        val mark = File(dir, STAMP_NAME)
        if (!png.isFile || !mark.isFile) return false
        return mark.readText(Charsets.UTF_8).trim() == stamp
    }

    fun read(dir: File, stamp: String): Pixmap? {
        if (!ready(dir, stamp)) return null
        return try {
            Pixmap(FileHandle(File(dir, PNG_NAME)))
        } catch (_: Exception) {
            null
        }
    }

    fun write(dir: File, stamp: String, pixmap: Pixmap) {
        dir.mkdirs()
        val png = File(dir, PNG_NAME)
        val tmp = File(dir, PNG_NAME + TMP_SUFFIX)
        PixmapIO.writePNG(FileHandle(tmp), pixmap)
        if (png.exists() && !png.delete()) {
            tmp.delete()
            return
        }
        if (!tmp.renameTo(png)) {
            tmp.delete()
            return
        }
        File(dir, STAMP_NAME).writeText(stamp, Charsets.UTF_8)
    }
}
