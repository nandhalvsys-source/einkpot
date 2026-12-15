package com.chmouel.liseur.data.store

import android.content.Context
import android.net.Uri
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal data class StoreBook(
    val id: String,
    val title: String,
    val author: String,
    val category: String,
    val priceLabel: String,
    val isFree: Boolean,
    val description: String,
    val coverUrl: String?,
    val sampleUrl: String?,
    val downloadUrl: String?,
    val checkoutUrl: String?,
    val unlockCode: String?,
)

internal sealed interface StoreCatalogResult {
    data class Success(val books: List<StoreBook>, val fromRemote: Boolean) : StoreCatalogResult
    data class Error(val message: String) : StoreCatalogResult
}

/**
 * Storefront catalog client for Einkpot.
 * Supports a custom remote JSON catalog URL (with sample + checkout + unlock)
 * and ships with a built-in public-domain starter catalog so the Store works
 * immediately out of the box.
 */
internal object StoreCatalog {
    private const val PREFS = "einkpot_store"
    private const val KEY_URL = "store_url"
    private const val KEY_UNLOCKED = "unlocked_ids"

    fun getStoreUrl(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_URL, "")
            .orEmpty()

    fun setStoreUrl(context: Context, url: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_URL, url.trim())
            .apply()
    }

    fun isUnlocked(context: Context, bookId: String): Boolean {
        val set = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_UNLOCKED, emptySet())
            .orEmpty()
        return bookId in set
    }

    fun markUnlocked(context: Context, bookId: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val updated = prefs.getStringSet(KEY_UNLOCKED, emptySet()).orEmpty().toMutableSet()
        updated.add(bookId)
        prefs.edit().putStringSet(KEY_UNLOCKED, updated).apply()
    }

    suspend fun fetchCatalog(storeUrl: String): StoreCatalogResult = withContext(Dispatchers.IO) {
        val trimmed = storeUrl.trim()
        if (trimmed.isEmpty()) {
            return@withContext StoreCatalogResult.Success(starterCatalog, fromRemote = false)
        }
        val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val body = runCatching {
            val conn = (URL(normalized).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Einkpot/1.0 (Android)")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    return@withContext StoreCatalogResult.Error("HTTP ${conn.responseCode}")
                }
                conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }.getOrElse {
            return@withContext StoreCatalogResult.Error(it.message ?: "Network error")
        }

        val books = runCatching { parseCatalogJson(body) }.getOrElse {
            return@withContext StoreCatalogResult.Error("Invalid store JSON")
        }
        StoreCatalogResult.Success(books, fromRemote = true)
    }

    suspend fun downloadBookFile(context: Context, fileUrl: String, idHint: String): Uri? =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "store").apply { mkdirs() }
            val ext = when {
                fileUrl.lowercase().contains(".pdf") -> "pdf"
                fileUrl.lowercase().contains(".cbz") -> "cbz"
                else -> "epub"
            }
            val safeId = idHint.lowercase().replace(Regex("[^a-z0-9]+"), "-").take(40).ifBlank { "book" }
            val outFile = File(dir, "$safeId.$ext")
            runCatching {
                val conn = (URL(fileUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Einkpot/1.0 (Android)")
                }
                try {
                    if (conn.responseCode !in 200..299) return@withContext null
                    conn.inputStream.use { input ->
                        outFile.outputStream().use { output -> input.copyTo(output) }
                    }
                } finally {
                    conn.disconnect()
                }
                Uri.fromFile(outFile)
            }.getOrNull()
        }

    private fun parseCatalogJson(raw: String): List<StoreBook> {
        val trimmed = raw.trim()
        val array = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            JSONObject(trimmed).getJSONArray("books")
        }
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val price = obj.optString("priceLabel", "Free")
                val isFree = obj.optBoolean("isFree", price.equals("Free", ignoreCase = true))
                add(
                    StoreBook(
                        id = obj.optString("id", "book-$i"),
                        title = obj.getString("title"),
                        author = obj.optString("author", "Unknown"),
                        category = obj.optString("category", "General"),
                        priceLabel = price,
                        isFree = isFree,
                        description = obj.optString("description", ""),
                        coverUrl = obj.optString("coverUrl", "").takeIf { it.isNotBlank() },
                        sampleUrl = obj.optString("sampleUrl", "").takeIf { it.isNotBlank() },
                        downloadUrl = obj.optString("downloadUrl", "").takeIf { it.isNotBlank() },
                        checkoutUrl = obj.optString("checkoutUrl", "").takeIf { it.isNotBlank() },
                        unlockCode = obj.optString("unlockCode", "").takeIf { it.isNotBlank() },
                    ),
                )
            }
        }
    }

    private val starterCatalog = listOf(
        StoreBook(
            id = "pg-meditations",
            title = "Meditations",
            author = "Marcus Aurelius",
            category = "Philosophy",
            priceLabel = "Free",
            isFree = true,
            description = "Personal writings of the Roman Emperor on Stoic philosophy, discipline, and clarity.",
            coverUrl = "https://www.gutenberg.org/cache/epub/2680/pg2680.cover.medium.jpg",
            sampleUrl = null,
            downloadUrl = "https://www.gutenberg.org/ebooks/2680.epub3.images",
            checkoutUrl = null,
            unlockCode = null,
        ),
        StoreBook(
            id = "pg-frankenstein",
            title = "Frankenstein; Or, The Modern Prometheus",
            author = "Mary Wollstonecraft Shelley",
            category = "Sci-Fi",
            priceLabel = "Free",
            isFree = true,
            description = "The classic gothic science-fiction masterpiece exploring creation and responsibility.",
            coverUrl = "https://www.gutenberg.org/cache/epub/84/pg84.cover.medium.jpg",
            sampleUrl = null,
            downloadUrl = "https://www.gutenberg.org/ebooks/84.epub3.images",
            checkoutUrl = null,
            unlockCode = null,
        ),
        StoreBook(
            id = "pg-pride",
            title = "Pride and Prejudice",
            author = "Jane Austen",
            category = "Fiction",
            priceLabel = "Free",
            isFree = true,
            description = "Timeless classic of wit, society, and character.",
            coverUrl = "https://www.gutenberg.org/cache/epub/1342/pg1342.cover.medium.jpg",
            sampleUrl = null,
            downloadUrl = "https://www.gutenberg.org/ebooks/1342.epub3.images",
            checkoutUrl = null,
            unlockCode = null,
        ),
        StoreBook(
            id = "pg-art-of-war",
            title = "The Art of War",
            author = "Sun Tzu",
            category = "Philosophy",
            priceLabel = "Free",
            isFree = true,
            description = "Ancient Chinese treatise on strategy, tactics, and decisive action.",
            coverUrl = "https://www.gutenberg.org/cache/epub/132/pg132.cover.medium.jpg",
            sampleUrl = null,
            downloadUrl = "https://www.gutenberg.org/ebooks/132.epub3.images",
            checkoutUrl = null,
            unlockCode = null,
        ),
        StoreBook(
            id = "pg-alice",
            title = "Alice's Adventures in Wonderland",
            author = "Lewis Carroll",
            category = "Fiction",
            priceLabel = "Free",
            isFree = true,
            description = "Down the rabbit hole into a surreal world of logic, riddles, and imagination.",
            coverUrl = "https://www.gutenberg.org/cache/epub/11/pg11.cover.medium.jpg",
            sampleUrl = null,
            downloadUrl = "https://www.gutenberg.org/ebooks/11.epub3.images",
            checkoutUrl = null,
            unlockCode = null,
        ),
    )
}
