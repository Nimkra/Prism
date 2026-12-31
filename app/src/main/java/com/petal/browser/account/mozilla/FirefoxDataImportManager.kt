package com.petal.browser.account.mozilla

import android.content.Context
import android.net.Uri
import com.petal.browser.database.HistoryBookmarkItem
import com.petal.browser.database.HistoryBookmarkRepository
import java.util.regex.Pattern

// Imports Firefox bookmark HTML exports into Petal.
object FirefoxDataImportManager {
    fun importFile(context: Context, uri: Uri): Int {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return 0
        val action = HistoryBookmarkRepository(context)
        action.open(true)
        return try {
            if (text.trimStart().startsWith("[")) {
                throw IllegalArgumentException("JSON browsing-history imports are no longer supported")
            }
            importBookmarksHtml(text, action)
        } finally { action.close() }
    }

    private fun importBookmarksHtml(text: String, action: HistoryBookmarkRepository): Int {
        val pattern = Pattern.compile("<A[^>]*HREF=\\\"([^\\\"]+)\\\"[^>]*>(.*?)</A>", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)
        val matcher = pattern.matcher(text)
        var count = 0
        while (matcher.find()) {
            val url = matcher.group(1)?.trim().orEmpty()
            val title = matcher.group(2)?.replace(Regex("<[^>]+>"), "")?.trim().orEmpty()
            if (url.startsWith("http://") || url.startsWith("https://")) {
                action.addBookmark(HistoryBookmarkItem(title.ifBlank { url }, url, 0L, 0L)); count++
            }
        }
        return count
    }
}
