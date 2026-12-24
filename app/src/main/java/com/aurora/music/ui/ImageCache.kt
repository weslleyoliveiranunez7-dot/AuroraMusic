package com.aurora.music.ui

import android.content.Context
import android.graphics.Bitmap
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.concurrent.thread

/** Capas baixadas ficam no aparelho (até 150 MB; as mais antigas saem ao abrir o app). */
object ImageCache {
    private var dir: File? = null

    fun init(context: Context) {
        val d = File(context.cacheDir, "capas").apply { mkdirs() }
        dir = d
        thread {
            var total = 0L
            d.listFiles()?.sortedByDescending { it.lastModified() }?.forEach {
                total += it.length()
                if (total > 150L * 1024 * 1024) it.delete()
            }
        }
    }

    /** Chamar fora da thread principal. */
    fun load(url: String, px: Int): Bitmap? = runCatching {
        val name = MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
        val file = File(dir, name)
        if (!file.exists()) {
            val tmp = File.createTempFile("capa", null, dir)
            val c = URL(url).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 8_000
                c.readTimeout = 12_000
                c.inputStream.use { i -> tmp.outputStream().use { i.copyTo(it) } }
                tmp.renameTo(file)
            } finally {
                c.disconnect()
                tmp.delete()
            }
        }
        decodeSampled(file.path, if (com.aurora.music.Leve.on) px / 2 else px) ?: run { file.delete(); null }
    }.getOrNull()
}
