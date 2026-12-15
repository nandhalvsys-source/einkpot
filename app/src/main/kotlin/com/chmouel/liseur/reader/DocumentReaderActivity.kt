package com.chmouel.liseur.reader

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chmouel.liseur.LiseurApplication
import com.chmouel.liseur.data.settings.AppSettings
import com.chmouel.liseur.ui.theme.LiseurTheme
import com.chmouel.liseur.ui.theme.SystemBarIcons
import com.chmouel.liseur.ui.theme.isDark
import java.io.File
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal enum class DocumentKind {
    PDF,
    CBZ,
    ;

    companion object {
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

        fun isImageEntry(name: String): Boolean {
            val ext = name.substringAfterLast('.', "").lowercase()
            return ext in IMAGE_EXTENSIONS && !name.startsWith("__MACOSX")
        }

        fun detect(context: Context, url: String): DocumentKind? {
            val lower = url.lowercase().substringBefore('?').substringBefore('#')
            if (lower.endsWith(".pdf")) return PDF
            if (lower.endsWith(".cbz")) return CBZ

            val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()?.lowercase()
            if (mime == "application/pdf") return PDF
            if (mime == "application/vnd.comicbook+zip" || mime == "application/x-cbz") return CBZ

            val name = queryDisplayName(context, uri)?.lowercase()
            if (name?.endsWith(".pdf") == true) return PDF
            if (name?.endsWith(".cbz") == true) return CBZ
            return null
        }

        fun queryDisplayName(context: Context, uri: Uri): String? {
            if (uri.scheme == "file") return uri.lastPathSegment
            return runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull() ?: uri.lastPathSegment
        }
    }
}

/**
 * Self-contained reader for PDF (via Android's PdfRenderer) and CBZ comic/manga
 * archives (via standard ZipInputStream), using only Android SDK APIs.
 */
class DocumentReaderActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val url = intent.getStringExtra(EXTRA_URL)
        val bookId = intent.getStringExtra(EXTRA_ID) ?: url
        if (url.isNullOrBlank()) {
            finish()
            return
        }

        val kind = DocumentKind.detect(this, url) ?: run {
            finish()
            return
        }

        val container = (application as LiseurApplication).container
        val prefs = getSharedPreferences("doc_progress", MODE_PRIVATE)
        val initialPage = prefs.getInt(bookId ?: url, 0)

        setContent {
            val settings by container.appSettings.settings.collectAsState(initial = AppSettings())
            val appIsDark = settings.themeMode.isDark()
            SystemBarIcons(dark = appIsDark)
            LiseurTheme(
                darkTheme = appIsDark,
                dynamicColor = false,
                appThemeStyle = settings.appThemeStyle,
            ) {
                DocumentReaderScreen(
                    url = url,
                    kind = kind,
                    initialPage = initialPage,
                    initialDarkInvert = appIsDark && kind == DocumentKind.PDF,
                    onSavePage = { page ->
                        prefs.edit().putInt(bookId ?: url, page).apply()
                    },
                    onBack = { finish() },
                )
            }
        }
    }

    companion object {
        private const val EXTRA_URL = "url"
        private const val EXTRA_ID = "id"

        fun intent(context: Context, url: String, id: String = url): Intent =
            Intent(context, DocumentReaderActivity::class.java)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_ID, id)
    }
}

private class DocumentSource(
    val kind: DocumentKind,
    val title: String,
    val pageCount: Int,
    private val context: Context,
    private val uri: Uri,
    private val pfd: ParcelFileDescriptor?,
    private val pdfRenderer: PdfRenderer?,
    private val cbzEntries: List<String>,
) {
    private val renderMutex = Mutex()

    suspend fun renderPage(index: Int, maxWidthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        if (index < 0 || index >= pageCount) return@withContext null
        renderMutex.withLock {
            when (kind) {
                DocumentKind.PDF -> {
                    val renderer = pdfRenderer ?: return@withLock null
                    runCatching {
                        renderer.openPage(index).use { page ->
                            val scale = (maxWidthPx.toFloat() / page.width.coerceAtLeast(1)).coerceIn(0.4f, 2.5f)
                            val width = (page.width * scale).toInt().coerceAtLeast(1)
                            val height = (page.height * scale).toInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            Canvas(bitmap).drawColor(AndroidColor.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap
                        }
                    }.getOrNull()
                }
                DocumentKind.CBZ -> {
                    val target = cbzEntries.getOrNull(index) ?: return@withLock null
                    runCatching {
                        openStream(context, uri)?.use { raw ->
                            ZipInputStream(raw).use { zip ->
                                var entry = zip.nextEntry
                                while (entry != null) {
                                    if (!entry.isDirectory && entry.name == target) {
                                        val bytes = zip.readBytes()
                                        val opts = BitmapFactory.Options().apply {
                                            inJustDecodeBounds = true
                                        }
                                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                                        var sample = 1
                                        while (opts.outWidth / sample > maxWidthPx * 2) {
                                            sample *= 2
                                        }
                                        val decodeOpts = BitmapFactory.Options().apply {
                                            inSampleSize = sample
                                        }
                                        return@withLock BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                                    }
                                    entry = zip.nextEntry
                                }
                            }
                        }
                        null
                    }.getOrNull()
                }
            }
        }
    }

    fun close() {
        runCatching { pdfRenderer?.close() }
        runCatching { pfd?.close() }
    }

    companion object {
        private fun openStream(context: Context, uri: Uri) = when (uri.scheme) {
            "file" -> uri.path?.let { File(it).inputStream() }
            else -> context.contentResolver.openInputStream(uri)
        }

        suspend fun open(context: Context, url: String, kind: DocumentKind): DocumentSource? =
            withContext(Dispatchers.IO) {
                val uri = Uri.parse(url)
                val title = DocumentKind.queryDisplayName(context, uri)
                    ?.substringBeforeLast('.')
                    ?: "Document"
                when (kind) {
                    DocumentKind.PDF -> {
                        val pfd = when (uri.scheme) {
                            "file" -> uri.path?.let { ParcelFileDescriptor.open(File(it), ParcelFileDescriptor.MODE_READ_ONLY) }
                            else -> context.contentResolver.openFileDescriptor(uri, "r")
                        } ?: return@withContext null
                        val renderer = runCatching { PdfRenderer(pfd) }.getOrElse {
                            runCatching { pfd.close() }
                            return@withContext null
                        }
                        DocumentSource(
                            kind = kind,
                            title = title,
                            pageCount = renderer.pageCount,
                            context = context,
                            uri = uri,
                            pfd = pfd,
                            pdfRenderer = renderer,
                            cbzEntries = emptyList(),
                        )
                    }
                    DocumentKind.CBZ -> {
                        val entries = mutableListOf<String>()
                        openStream(context, uri)?.use { raw ->
                            ZipInputStream(raw).use { zip ->
                                var entry = zip.nextEntry
                                while (entry != null) {
                                    if (!entry.isDirectory && DocumentKind.isImageEntry(entry.name)) {
                                        entries.add(entry.name)
                                    }
                                    entry = zip.nextEntry
                                }
                            }
                        }
                        entries.sort()
                        if (entries.isEmpty()) return@withContext null
                        DocumentSource(
                            kind = kind,
                            title = title,
                            pageCount = entries.size,
                            context = context,
                            uri = uri,
                            pfd = null,
                            pdfRenderer = null,
                            cbzEntries = entries,
                        )
                    }
                }
            }
    }
}

private val InvertColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

@Composable
private fun DocumentReaderScreen(
    url: String,
    kind: DocumentKind,
    initialPage: Int,
    initialDarkInvert: Boolean,
    onSavePage: (Int) -> Unit,
    onBack: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var source by remember { mutableStateOf<DocumentSource?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    var currentPage by remember { mutableIntStateOf(initialPage.coerceAtLeast(0)) }
    var pageBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showChrome by remember { mutableStateOf(true) }
    var invertPdf by remember { mutableStateOf(initialDarkInvert) }
    var pageFlipOpen by remember { mutableStateOf(false) }
    var inkNotesOpen by remember { mutableStateOf(false) }
    var pinnedPage by remember { mutableIntStateOf(initialPage.coerceAtLeast(0)) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(url, kind) {
        val opened = DocumentSource.open(context, url, kind)
        if (opened == null || opened.pageCount == 0) {
            loadFailed = true
        } else {
            source = opened
            currentPage = currentPage.coerceIn(0, opened.pageCount - 1)
            pinnedPage = currentPage
        }
    }

    DisposableEffect(source) {
        onDispose { source?.close() }
    }

    LaunchedEffect(source, currentPage) {
        val src = source ?: return@LaunchedEffect
        scale = 1f
        offset = Offset.Zero
        onSavePage(currentPage)
        pageBitmap = src.renderPage(currentPage, maxWidthPx = 1440)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        when {
            loadFailed -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Could not open ${kind.name} file", style = MaterialTheme.typography.titleMedium)
                        Button(onClick = onBack) { Text("Back") }
                    }
                }
            }
            source == null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            else -> {
                val src = source!!
                Box(Modifier.fillMaxSize()) {
                    // Page Canvas
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(currentPage, src.pageCount) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (scale > 1.05f) {
                                            scale = 1f
                                            offset = Offset.Zero
                                        } else {
                                            scale = 2f
                                        }
                                    },
                                    onTap = { tap ->
                                        if (scale <= 1.05f) {
                                            val third = size.width / 3f
                                            when {
                                                tap.x < third && currentPage > 0 -> currentPage--
                                                tap.x > third * 2 && currentPage < src.pageCount - 1 -> currentPage++
                                                else -> showChrome = !showChrome
                                            }
                                        } else {
                                            showChrome = !showChrome
                                        }
                                    },
                                )
                            }
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                    scale = nextScale
                                    offset = if (nextScale > 1.01f) {
                                        offset + pan
                                    } else {
                                        Offset.Zero
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        val bmp = pageBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Page ${currentPage + 1}",
                                contentScale = ContentScale.Fit,
                                colorFilter = if (invertPdf && kind == DocumentKind.PDF) InvertColorFilter else null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        translationX = offset.x,
                                        translationY = offset.y,
                                    ),
                            )
                        } else {
                            CircularProgressIndicator()
                        }
                    }

                    // Top Chrome
                    if (showChrome) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .statusBarsPadding()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                IconButton(onClick = onBack) {
                                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = src.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${kind.name} · Page ${currentPage + 1} / ${src.pageCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (kind == DocumentKind.PDF) {
                                    IconButton(onClick = { invertPdf = !invertPdf }) {
                                        Icon(
                                            Icons.Outlined.Contrast,
                                            contentDescription = "Invert PDF",
                                            tint = if (invertPdf) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                                IconButton(onClick = { inkNotesOpen = true }) {
                                    Icon(Icons.Outlined.Draw, contentDescription = "Handwriting Note")
                                }
                                IconButton(onClick = {
                                    pinnedPage = currentPage
                                    pageFlipOpen = true
                                }) {
                                    Icon(Icons.Outlined.GridView, contentDescription = "Page Flip")
                                }
                            }
                        }

                        // Bottom Scrubber
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter),
                        ) {
                            Column(
                                modifier = Modifier
                                    .navigationBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                if (src.pageCount > 1) {
                                    Slider(
                                        value = currentPage.toFloat(),
                                        onValueChange = { currentPage = it.toInt().coerceIn(0, src.pageCount - 1) },
                                        valueRange = 0f..(src.pageCount - 1).toFloat(),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(
                                        onClick = { if (currentPage > 0) currentPage-- },
                                        enabled = currentPage > 0,
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous")
                                    }
                                    val pct = (((currentPage + 1) * 100f) / src.pageCount.coerceAtLeast(1)).toInt()
                                    Text(
                                        text = "Page ${currentPage + 1} of ${src.pageCount} ($pct%)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    IconButton(
                                        onClick = { if (currentPage < src.pageCount - 1) currentPage++ },
                                        enabled = currentPage < src.pageCount - 1,
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next")
                                    }
                                }
                            }
                        }
                    }

                    // Page Flip Grid Overlay
                    if (pageFlipOpen) {
                        PageFlipDocumentOverlay(
                            source = src,
                            currentPage = currentPage,
                            pinnedPage = pinnedPage,
                            invertPdf = invertPdf && kind == DocumentKind.PDF,
                            onSelectPage = { page ->
                                currentPage = page
                                pageFlipOpen = false
                            },
                            onReturnPinned = {
                                currentPage = pinnedPage
                                pageFlipOpen = false
                            },
                            onDismiss = { pageFlipOpen = false },
                        )
                    }

                    // Handwriting / Ink Notes Overlay
                    if (inkNotesOpen) {
                        InkNotesOverlay(
                            noteKey = "$url#p$currentPage",
                            subtitle = "${src.title} · Page ${currentPage + 1}",
                            onDismiss = { inkNotesOpen = false },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PageFlipDocumentOverlay(
    source: DocumentSource,
    currentPage: Int,
    pinnedPage: Int,
    invertPdf: Boolean,
    onSelectPage: (Int) -> Unit,
    onReturnPinned: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Close")
                }
                Column(Modifier.weight(1f)) {
                    Text("Page Flip", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Pinned at page ${pinnedPage + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(onClick = onReturnPinned) {
                    Icon(Icons.Outlined.PushPin, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Return p.${pinnedPage + 1}")
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(110.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items((0 until source.pageCount).toList(), key = { it }) { pageIndex ->
                    var thumb by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(pageIndex) {
                        thumb = source.renderPage(pageIndex, maxWidthPx = 280)
                    }
                    val isCurrent = pageIndex == currentPage
                    val isPinned = pageIndex == pinnedPage
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { onSelectPage(pageIndex) }
                            .border(
                                width = if (isCurrent || isPinned) 2.dp else 1.dp,
                                color = when {
                                    isCurrent -> MaterialTheme.colorScheme.primary
                                    isPinned -> MaterialTheme.colorScheme.secondary
                                    else -> MaterialTheme.colorScheme.outline
                                },
                                shape = MaterialTheme.shapes.small,
                            )
                            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.small)
                            .padding(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            val bmp = thumb
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Page ${pageIndex + 1}",
                                    contentScale = ContentScale.Crop,
                                    colorFilter = if (invertPdf) InvertColorFilter else null,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Text("${pageIndex + 1}", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isPinned) "p.${pageIndex + 1} (Pin)" else "p.${pageIndex + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isCurrent || isPinned) FontWeight.Bold else FontWeight.Normal,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
