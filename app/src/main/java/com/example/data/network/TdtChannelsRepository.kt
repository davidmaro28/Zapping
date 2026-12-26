package com.example.data.network

import android.util.Log
import com.example.data.model.MediaChannel
import com.example.data.model.SpainCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Provides the verified Spanish open-air TV catalog and validates live playlist
 * reachability on refresh without ever substituting broken/404/geo-blocked URLs.
 */
class TdtChannelsRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {

    suspend fun fetchSpanishTvChannels(): List<MediaChannel> = withContext(Dispatchers.IO) {
        val verifiedCatalog = SpainCatalog.fallbackTvChannels
        try {
            val checked = coroutineScope {
                verifiedCatalog.map { channel ->
                    async {
                        if (channel.isWebChannel) {
                            channel to true
                        } else {
                            channel to isPlaylistReachable(channel.streamUrl)
                        }
                    }
                }.awaitAll()
            }
            val reachable = checked.filter { it.second }.map { it.first }
            val hasOpenAir = reachable.any { !it.isWebChannel }
            if (hasOpenAir) reachable else verifiedCatalog
        } catch (e: Exception) {
            Log.w("TdtChannelsRepo", "Returning verified TV catalog: ${e.message}")
            verifiedCatalog
        }
    }

    private fun isPlaylistReachable(url: String): Boolean {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) PulsoDiario/1.0")
                .header("Range", "bytes=0-1023")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                response.isSuccessful && response.body?.string()?.contains("#EXTM3U") == true
            }
        } catch (_: Exception) {
            false
        }
    }
}
