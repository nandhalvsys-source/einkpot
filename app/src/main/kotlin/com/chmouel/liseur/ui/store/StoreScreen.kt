package com.chmouel.liseur.ui.store

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.chmouel.liseur.data.store.StoreBook
import com.chmouel.liseur.data.store.StoreCatalog
import com.chmouel.liseur.data.store.StoreCatalogResult
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreScreen(
    bottomBarSpace: Dp = 0.dp,
    onImportDownloadedBook: (Uri) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var storeUrl by remember { mutableStateOf(StoreCatalog.getStoreUrl(context)) }
    var books by remember { mutableStateOf<List<StoreBook>>(emptyList()) }
    var fromRemote by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }

    var urlDialogOpen by remember { mutableStateOf(false) }
    var unlockTarget by remember { mutableStateOf<StoreBook?>(null) }

    LaunchedEffect(storeUrl, refreshTick) {
        loading = true
        errorMessage = null
        when (val res = StoreCatalog.fetchCatalog(storeUrl)) {
            is StoreCatalogResult.Success -> {
                books = res.books
                fromRemote = res.fromRemote
            }
            is StoreCatalogResult.Error -> {
                errorMessage = res.message
            }
        }
        loading = false
    }

    val categories = remember(books) {
        listOf("All") + books.map { it.category }.distinct().sorted()
    }

    val filteredBooks = remember(books, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        books.filter { b ->
            val catMatch = selectedCategory == "All" || b.category.equals(selectedCategory, ignoreCase = true)
            val qMatch = q.isEmpty() ||
                b.title.lowercase().contains(q) ||
                b.author.lowercase().contains(q) ||
                b.category.lowercase().contains(q)
            catMatch && qMatch
        }
    }

    fun downloadAndOpen(bookId: String, fileUrl: String) {
        scope.launch {
            downloadingId = bookId
            val uri = StoreCatalog.downloadBookFile(context, fileUrl, bookId)
            downloadingId = null
            if (uri != null) {
                onImportDownloadedBook(uri)
            } else {
                snackbar.showSnackbar("Download failed. Check your connection.")
            }
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbar, modifier = Modifier.padding(bottom = bottomBarSpace)) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Einkpot Store", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (fromRemote) "Custom Catalog" else "Featured Catalog",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { urlDialogOpen = true }) {
                        Icon(Icons.Outlined.Link, contentDescription = "Configure Store URL")
                    }
                    IconButton(onClick = { refreshTick++ }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh Catalog")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search books, authors, genres...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) },
                    )
                }
            }

            when {
                loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                errorMessage != null -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Could not load store catalog: $errorMessage",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Button(onClick = { refreshTick++ }) { Text("Retry") }
                        }
                    }
                }
                filteredBooks.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No matching books found", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 24.dp + bottomBarSpace,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(filteredBooks, key = { it.id }) { book ->
                            val unlocked = book.isFree || StoreCatalog.isUnlocked(context, book.id)
                            val isBusy = downloadingId == book.id
                            StoreBookCard(
                                book = book,
                                unlocked = unlocked,
                                busy = isBusy,
                                onReadSample = {
                                    book.sampleUrl?.let { downloadAndOpen("${book.id}-sample", it) }
                                },
                                onPrimaryAction = {
                                    if (unlocked && book.downloadUrl != null) {
                                        downloadAndOpen(book.id, book.downloadUrl)
                                    } else {
                                        unlockTarget = book
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (urlDialogOpen) {
        var draftUrl by remember { mutableStateOf(storeUrl) }
        AlertDialog(
            onDismissRequest = { urlDialogOpen = false },
            title = { Text("Storefront Catalog URL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter your store.json URL to sell your own books, or leave blank for the built-in catalog.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = draftUrl,
                        onValueChange = { draftUrl = it },
                        label = { Text("https://.../store.json") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    StoreCatalog.setStoreUrl(context, draftUrl)
                    storeUrl = draftUrl.trim()
                    urlDialogOpen = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { urlDialogOpen = false }) { Text("Cancel") }
            },
        )
    }

    unlockTarget?.let { target ->
        var codeInput by remember { mutableStateOf("") }
        var codeError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { unlockTarget = null },
            title = { Text("Buy / Unlock Book") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${target.title} — ${target.priceLabel}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    target.checkoutUrl?.let { checkout ->
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(checkout)))
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.ShoppingBag, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Checkout Page")
                        }
                    }
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = {
                            codeInput = it
                            codeError = null
                        },
                        label = { Text("Unlock / License Code") },
                        singleLine = true,
                        isError = codeError != null,
                    )
                    codeError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val expected = target.unlockCode
                    if (expected == null || codeInput.trim().equals(expected, ignoreCase = true)) {
                        StoreCatalog.markUnlocked(context, target.id)
                        unlockTarget = null
                        target.downloadUrl?.let { downloadAndOpen(target.id, it) }
                    } else {
                        codeError = "Invalid unlock code"
                    }
                }) {
                    Icon(Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Unlock & Download")
                }
            },
            dismissButton = {
                TextButton(onClick = { unlockTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun StoreBookCard(
    book: StoreBook,
    unlocked: Boolean,
    busy: Boolean,
    onReadSample: () -> Unit,
    onPrimaryAction: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(74.dp)
                    .aspectRatio(2f / 3f)
                    .clip(MaterialTheme.shapes.small)
                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (book.coverUrl != null) {
                    AsyncImage(
                        model = book.coverUrl,
                        contentDescription = book.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = book.title.take(12),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(6.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = book.category.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                    )
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        Text(
                            text = if (unlocked && !book.isFree) "OWNED" else book.priceLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }

                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = book.author,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (book.description.isNotBlank()) {
                    Text(
                        text = book.description,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    if (book.sampleUrl != null && !unlocked) {
                        OutlinedButton(
                            onClick = onReadSample,
                            enabled = !busy,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text("Sample")
                        }
                    }
                    Button(
                        onClick = onPrimaryAction,
                        enabled = !busy && (book.downloadUrl != null || book.checkoutUrl != null),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = if (unlocked) Icons.Outlined.CloudDownload else Icons.Outlined.ShoppingBag,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (unlocked) "Get Book" else "Buy ${book.priceLabel}")
                        }
                    }
                }
            }
        }
    }
}
