package com.petal.browser.download

import android.content.Context

/**
 * DownloadSource
 * Authoritative classification for all download origins and plugins in Prism.
 * Every download source coordinates with or delegates to the unified download subsystem.
 */
enum class DownloadSource(val identifier: String, val displayName: String) {
    // Primary browser core: Mozilla AbstractFetchDownloadService + GeckoViewFetchClient + PetalParallelFetchClient.
    HTTP_MOZILLA("mozilla", "Browser Core"),

    // Kept only to display download records created by older builds.
    YTDLP("ytdlp", "Legacy media download"),

    // The built-in self-updater (GitHub flavor). Bytes still move through the Mozilla pipeline; this tag only classifies the row.
    UPDATE("update", "App Update"),

    // blob:/data: payloads that exist only inside the page and are written out by Prism itself.
    BLOB("blob", "Page Data"),

    // Kept only to display stream-download records created by older builds.
    STREAM("stream", "Stream / HLS");

    // True when Mozilla's download service owns the bytes and the notifications for this source.
    val isMozillaOwned: Boolean
        get() = this == HTTP_MOZILLA || this == UPDATE

    companion object {
        @JvmStatic
        fun fromIdentifier(id: String): DownloadSource {
            return values().firstOrNull { it.identifier.equals(id, ignoreCase = true) } ?: HTTP_MOZILLA
        }
    }
}

/**
 * PetalDownloadPlugin
 * Interface for secondary download sources plugging into Prism's unified core.
 */
interface PetalDownloadPlugin {
    val source: DownloadSource
    fun canHandle(url: String, mimeType: String?): Boolean
    fun handle(
        context: Context,
        url: String,
        fileName: String? = null,
        mimeType: String? = null,
        headers: Map<String, String> = emptyMap()
    ): Boolean
}
