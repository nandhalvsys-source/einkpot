package com.chmouel.liseur.data.library

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pure-Kotlin Web Article -> EPUB 3 packager using only standard JDK APIs
 * (HttpURLConnection + ZipOutputStream). Fetches public web pages requested
 * by the user and packages readable text into a local EPUB.
 */
internal object ArticleClipper {
    private val STRIP_BLOCKS = Regex(
        "<(script|style|noscript|svg|nav|header|footer|aside|form)[^>]*>[\\s\\S]*?</\\1>",
        RegexOption.IGNORE_CASE,
    )
    private val TITLE_REGEX = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
    private val BLOCK_REGEX = Regex(
        "<(h[1-4]|p|blockquote|li)[^>]*>([\\s\\S]*?)</\\1>",
        RegexOption.IGNORE_CASE,
    )
    private val TAG_REGEX = Regex("<[^>]+>")
    private val WHITESPACE_REGEX = Regex("\\s+")

    suspend fun clipToEpub(context: Context, rawUrl: String): File? = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val parsed = runCatching { URL(normalized) }.getOrNull() ?: return@withContext null
        if (parsed.protocol != "http" && parsed.protocol != "https") return@withContext null

        val html = fetchHtml(parsed) ?: return@withContext null
        val cleaned = STRIP_BLOCKS.replace(html, "")
        val title = TITLE_REGEX.find(cleaned)?.groupValues?.getOrNull(1)
            ?.let(::stripAndDecode)
            ?.takeIf { it.isNotBlank() }
            ?: parsed.host

        val blocks = BLOCK_REGEX.findAll(cleaned).mapNotNull { match ->
            val tag = match.groupValues[1].lowercase()
            val text = stripAndDecode(match.groupValues[2])
            if (text.length < 2) null else tag to text
        }.toList()

        val bodyHtml = if (blocks.isNotEmpty()) {
            blocks.joinToString("\n") { (tag, text) ->
                "<$tag>${escapeXml(text)}</$tag>"
            }
        } else {
            val fallback = stripAndDecode(cleaned).take(20_000)
            if (fallback.isBlank()) return@withContext null
            "<p>${escapeXml(fallback)}</p>"
        }

        val dir = File(context.filesDir, "articles").apply { mkdirs() }
        val safeName = title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(48)
            .ifBlank { "article" }
        val outFile = File(dir, "$safeName-${System.currentTimeMillis()}.epub")
        writeEpub(outFile, title, parsed.host, normalized, bodyHtml)
        outFile
    }

    private fun fetchHtml(url: URL): String? = runCatching {
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Einkpot/1.0 (Android)")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun stripAndDecode(html: String): String {
        val noTags = TAG_REGEX.replace(html, " ")
        val decoded = noTags
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&rsquo;", "’")
            .replace("&lsquo;", "‘")
            .replace("&rdquo;", "”")
            .replace("&ldquo;", "“")
        return WHITESPACE_REGEX.replace(decoded, " ").trim()
    }

    private fun escapeXml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun writeEpub(
        outFile: File,
        title: String,
        author: String,
        sourceUrl: String,
        bodyHtml: String,
    ) {
        val uid = "urn:uuid:${UUID.randomUUID()}"
        val safeTitle = escapeXml(title)
        val safeAuthor = escapeXml(author)
        val safeUrl = escapeXml(sourceUrl)

        val containerXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
              <rootfiles>
                <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
              </rootfiles>
            </container>
        """.trimIndent()

        val contentOpf = """
            <?xml version="1.0" encoding="UTF-8"?>
            <package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="uid">
              <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                <dc:identifier id="uid">$uid</dc:identifier>
                <dc:title>$safeTitle</dc:title>
                <dc:creator>$safeAuthor</dc:creator>
                <dc:language>en</dc:language>
                <dc:source>$safeUrl</dc:source>
              </metadata>
              <manifest>
                <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
                <item id="article" href="article.xhtml" media-type="application/xhtml+xml"/>
              </manifest>
              <spine>
                <itemref idref="article"/>
              </spine>
            </package>
        """.trimIndent()

        val navXhtml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE html>
            <html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops">
            <head><title>$safeTitle</title></head>
            <body>
              <nav epub:type="toc">
                <ol><li><a href="article.xhtml">$safeTitle</a></li></ol>
              </nav>
            </body>
            </html>
        """.trimIndent()

        val articleXhtml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE html>
            <html xmlns="http://www.w3.org/1999/xhtml">
            <head><title>$safeTitle</title></head>
            <body>
              <h1>$safeTitle</h1>
              <p><em>Source: $safeUrl</em></p>
              $bodyHtml
            </body>
            </html>
        """.trimIndent()

        ZipOutputStream(outFile.outputStream()).use { zip ->
            val mimeBytes = "application/epub+zip".toByteArray(StandardCharsets.US_ASCII)
            val crc = CRC32().apply { update(mimeBytes) }.value
            val mimeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimeBytes.size.toLong()
                compressedSize = mimeBytes.size.toLong()
                this.crc = crc
            }
            zip.putNextEntry(mimeEntry)
            zip.write(mimeBytes)
            zip.closeEntry()

            fun addText(path: String, content: String) {
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }

            addText("META-INF/container.xml", containerXml)
            addText("OEBPS/content.opf", contentOpf)
            addText("OEBPS/nav.xhtml", navXhtml)
            addText("OEBPS/article.xhtml", articleXhtml)
        }
    }
}
