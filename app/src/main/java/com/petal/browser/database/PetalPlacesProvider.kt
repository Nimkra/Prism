package com.petal.browser.database

import android.content.Context
import android.util.Log
import androidx.preference.PreferenceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mozilla.components.browser.storage.sync.PlacesBookmarksStorage
import mozilla.components.browser.storage.sync.PlacesHistoryStorage
import mozilla.components.concept.storage.BookmarkInfo
import mozilla.components.concept.storage.BookmarkNode
import mozilla.components.concept.storage.BookmarkNodeType

/**
 * PetalPlacesProvider
 * Storage for bookmarks backed by Mozilla Android Components [PlacesBookmarksStorage].
 *
 * Implements a one-time idempotent migration from legacy SQLite tables ("Ninja4.db"),
 * keeping bookmark consumers in lockstep.
 */
object PetalPlacesProvider {
    private const val TAG = "PetalPlacesProvider"
    private const val PREF_MIGRATED = "sp_places_migrated_from_legacy_sqlite_v1"

    // Mozilla Places Canonical Root GUIDs
    private const val BOOKMARK_ROOT_GUID = "root________"
    private const val BOOKMARK_MOBILE_GUID = "mobile______"

    @Volatile
    private var bookmarksStorage: PlacesBookmarksStorage? = null

    @Synchronized
    fun getBookmarksStorage(context: Context): PlacesBookmarksStorage {
        val appContext = context.applicationContext
        bookmarksStorage?.let {
            migrateIfNeeded(appContext, it)
            return it
        }
        val storage = PlacesBookmarksStorage(appContext)
        bookmarksStorage = storage
        migrateIfNeeded(appContext, storage)
        return storage
    }

    private fun migrateIfNeeded(appContext: Context, bookmarks: PlacesBookmarksStorage) {
        val sp = PreferenceManager.getDefaultSharedPreferences(appContext)
        if (sp.getBoolean(PREF_MIGRATED, false)) return

        val helper = PetalDatabaseOpenHelper(appContext)
        val oldDb = try {
            helper.readableDatabase
        } catch (t: Exception) {
            Log.e(TAG, "Could not open legacy database; bookmark migration will retry", t)
            return
        }

        try {
            val cursor = oldDb.query(
                HistoryBookmarkContract.TABLE_BOOKMARK,
                arrayOf(
                    HistoryBookmarkContract.COLUMN_TITLE,
                    HistoryBookmarkContract.COLUMN_URL
                ),
                null, null, null, null, null
            )
            cursor.use { c ->
                runBlocking(Dispatchers.IO) {
                    val root = bookmarks.getTree(BOOKMARK_ROOT_GUID, true).getOrThrow()
                        ?: throw IllegalStateException("Places returned no bookmark root")
                    val existingUrls = mutableSetOf<String>()
                    fun collectUrls(node: BookmarkNode) {
                        if (node.type == BookmarkNodeType.ITEM) {
                            node.url?.let { existingUrls.add(normalizeUrl(it)) }
                        }
                        node.children?.forEach(::collectUrls)
                    }
                    collectUrls(root)

                    val titleCol = c.getColumnIndex(HistoryBookmarkContract.COLUMN_TITLE)
                    val urlCol = c.getColumnIndex(HistoryBookmarkContract.COLUMN_URL)
                    while (c.moveToNext()) {
                        val url = if (urlCol >= 0) c.getString(urlCol)?.trim() else null
                        if (url.isNullOrBlank() || !url.startsWith("http") || !existingUrls.add(url)) continue
                        val title = if (titleCol >= 0) c.getString(titleCol).orEmpty() else ""
                        bookmarks.addItem(
                            parentGuid = BOOKMARK_MOBILE_GUID,
                            url = url,
                            title = title.ifBlank { url }.trim(),
                            position = null
                        ).getOrThrow()
                    }
                }
            }
            sp.edit().putBoolean(PREF_MIGRATED, true).apply()
            Log.i(TAG, "Places migration from legacy SQLite completed.")
        } catch (t: Exception) {
            Log.e(TAG, "Legacy bookmark migration failed; it will retry", t)
        } finally {
            helper.close()
        }
    }

    private fun normalizeUrl(url: String): String = url.trim()

    private fun findBookmarkNode(root: BookmarkNode?, targetUrl: String): BookmarkNode? {
        if (root == null) return null
        if (root.type == BookmarkNodeType.ITEM && root.url?.let(::normalizeUrl) == targetUrl) {
            return root
        }
        root.children?.forEach { child ->
            val found = findBookmarkNode(child, targetUrl)
            if (found != null) return found
        }
        return null
    }

    fun getAllBookmarks(context: Context): List<Record> {
        val bm = getBookmarksStorage(context)
        val readingList = PetalReadingList.all(context)
        return runBlocking(Dispatchers.IO) {
            val root = bm.getTree(BOOKMARK_ROOT_GUID, true).getOrNull() ?: return@runBlocking emptyList<Record>()
            val result = mutableListOf<Record>()
            fun traverse(node: BookmarkNode) {
                val url = node.url
                if (node.type == BookmarkNodeType.ITEM && !url.isNullOrBlank()) {
                    val title = node.title?.ifBlank { url } ?: url
                    val timestamp = System.currentTimeMillis()
                    result.add(Record(title, url, timestamp, timestamp).also { it.isReadingList = readingList.contains(url.trim()) })
                }
                node.children?.forEach { traverse(it) }
            }
            traverse(root)
            result
        }
    }

    fun addBookmark(context: Context, record: HistoryBookmarkItem) {
        val url = record.url.trim()
        val title = record.title.ifBlank { url }.trim()
        if (url.isBlank() || !url.startsWith("http")) return

        val bm = getBookmarksStorage(context)
        runBlocking(Dispatchers.IO) {
            val root = bm.getTree(BOOKMARK_ROOT_GUID, true).getOrNull()
            val existing = findBookmarkNode(root, url)
            if (existing != null) {
                try {
                    bm.updateNode(
                        guid = existing.guid,
                        info = BookmarkInfo(
                            parentGuid = null,
                            position = null,
                            title = title,
                            url = url
                        )
                    )
                } catch (_: Throwable) {}
            } else {
                try {
                    bm.addItem(BOOKMARK_MOBILE_GUID, url, title, null)
                } catch (_: Throwable) {}
            }
        }
    }

    fun updateBookmark(context: Context, oldUrl: String?, newTitle: String?, newUrl: String?): Boolean {
        if (oldUrl.isNullOrBlank() || newUrl.isNullOrBlank()) return false
        val bm = getBookmarksStorage(context)
        return runBlocking(Dispatchers.IO) {
            val root = bm.getTree(BOOKMARK_ROOT_GUID, true).getOrNull()
            val existing = findBookmarkNode(root, oldUrl.trim()) ?: return@runBlocking false
            try {
                bm.updateNode(
                    guid = existing.guid,
                    info = BookmarkInfo(
                        parentGuid = null,
                        position = null,
                        title = if (!newTitle.isNullOrBlank()) newTitle.trim() else newUrl.trim(),
                        url = newUrl.trim()
                    )
                )
                true
            } catch (_: Throwable) {
                false
            }
        }
    }

    fun deleteBookmark(context: Context, url: String?) {
        if (url.isNullOrBlank()) return
        val bm = getBookmarksStorage(context)
        runBlocking(Dispatchers.IO) {
            val root = bm.getTree(BOOKMARK_ROOT_GUID, true).getOrNull()
            val existing = findBookmarkNode(root, url.trim()) ?: return@runBlocking
            try {
                bm.deleteNode(existing.guid)
            } catch (_: Throwable) {}
        }
    }

    // Deletes several bookmarks with one read of the bookmark tree.
    fun deleteBookmarks(context: Context, urls: Collection<String>) {
        if (urls.isEmpty()) return
        val want = urls.map { it.trim() }.toHashSet()
        val bm = getBookmarksStorage(context)
        runBlocking(Dispatchers.IO) {
            val root = bm.getTree(BOOKMARK_ROOT_GUID, true).getOrNull() ?: return@runBlocking
            val guids = ArrayList<String>()
            fun walk(node: BookmarkNode) {
                val u = node.url
                if (node.type == BookmarkNodeType.ITEM && u != null && u.trim() in want) guids.add(node.guid)
                node.children?.forEach { walk(it) }
            }
            walk(root)
            for (g in guids) { try { bm.deleteNode(g) } catch (_: Throwable) {} }
        }
        for (u in want) PetalReadingList.set(context, u, false)
    }

    fun checkBookmark(context: Context, url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val bm = getBookmarksStorage(context)
        return runBlocking(Dispatchers.IO) {
            val root = bm.getTree(BOOKMARK_ROOT_GUID, true).getOrNull()
            findBookmarkNode(root, url.trim()) != null
        }
    }

    fun clearBookmarks(context: Context) {
        val bm = getBookmarksStorage(context)
        runBlocking(Dispatchers.IO) {
            val root = bm.getTree(BOOKMARK_ROOT_GUID, true).getOrNull() ?: return@runBlocking
            suspend fun deleteRecursive(node: BookmarkNode) {
                if (node.type == BookmarkNodeType.ITEM) {
                    try { bm.deleteNode(node.guid) } catch (_: Throwable) {}
                }
                node.children?.forEach { deleteRecursive(it) }
            }
            deleteRecursive(root)
        }
    }

    fun clearHistory(context: Context): Boolean {
        return try {
            runBlocking(Dispatchers.IO) {
                PlacesHistoryStorage(context.applicationContext).deleteEverything()
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to clear Places history", e)
            false
        }
    }

}
