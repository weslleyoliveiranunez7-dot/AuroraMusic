@file:OptIn(UnstableApi::class)

package com.aurora.music.online

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import java.io.IOException

/**
 * Pede o arquivo ao googlevideo em pedaços (Range), em vez de um download único que
 * o servidor estrangula ou corta no meio. Link recusado (403/410) é descartado.
 */
class ChunkedDataSource(private val upstream: DataSource) : DataSource {
    private var spec: DataSpec? = null
    private var position = 0L
    private var remaining = 0L
    private var chunkLeft = 0L
    private var chunked = false

    override fun addTransferListener(transferListener: TransferListener) = upstream.addTransferListener(transferListener)

    override fun open(dataSpec: DataSpec): Long {
        spec = dataSpec
        position = dataSpec.position
        val total = dataSpec.uri.getQueryParameter("clen")?.toLongOrNull()
        chunked = total != null && position < total
        if (!chunked) return openUpstream(dataSpec)
        val left = total!! - position
        remaining = if (dataSpec.length == C.LENGTH_UNSET.toLong()) left else minOf(dataSpec.length, left)
        openChunk()
        return remaining
    }

    private fun openChunk() {
        chunkLeft = minOf(CHUNK, remaining)
        openUpstream(spec!!.buildUpon().setPosition(position).setLength(chunkLeft).build())
    }

    private fun openUpstream(s: DataSpec): Long = try {
        upstream.open(s)
    } catch (e: HttpDataSource.InvalidResponseCodeException) {
        if (e.responseCode == 403 || e.responseCode == 410) YouTube.reject(s.uri.toString())
        throw e
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (!chunked) return upstream.read(buffer, offset, length)
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        if (chunkLeft == 0L) {
            upstream.close()
            openChunk()
        }
        val n = upstream.read(buffer, offset, minOf(length.toLong(), chunkLeft).toInt())
        // Conexão cortada antes do fim: vira erro para o player tentar de novo, sem guardar música pela metade.
        if (n == C.RESULT_END_OF_INPUT) throw IOException("Conexão cortada")
        position += n
        remaining -= n
        chunkLeft -= n
        return n
    }

    override fun getUri(): Uri? = upstream.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() = upstream.close()

    class Factory(private val upstream: DataSource.Factory) : DataSource.Factory {
        override fun createDataSource(): DataSource = ChunkedDataSource(upstream.createDataSource())
    }

    private companion object {
        const val CHUNK = 2L * 1024 * 1024
    }
}
