package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.DiscoveredNomadPeer
import com.example.core.RemoteDocDetail
import com.example.core.RemoteServerInfo
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import com.example.ui.theme.ReadingSerifFamily

/**
 * Modal bottom sheet opened from the header three-dot menu ("Connect to Server").
 * Shows nearby auto-discovered NOMAD Field Servers on the same Wi-Fi, manual IP/URL
 * input, optional password, and connected peer actions (refresh, upload/share, disconnect).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FieldServerConnectSheet(
    discoveredPeers: List<DiscoveredNomadPeer>,
    connectedServer: RemoteServerInfo?,
    isConnecting: Boolean,
    errorText: String?,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onConnect: (String, String) -> Unit,
    onDisconnect: () -> Unit,
    onRefreshRemote: () -> Unit,
    onUploadLocalUri: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    var serverAddress by remember { mutableStateOf(connectedServer?.baseUrl.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var showQrScanner by remember { mutableStateOf(false) }

    val uploadPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onUploadLocalUri(uri)
    }

    DisposableEffect(Unit) {
        onStartDiscovery()
        onDispose { onStopDiscovery() }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Connect to Field Server",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                IconButton(onClick = onStartDiscovery) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan Wi-Fi")
                }
            }

            if (connectedServer != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NomadTheme.colors.okContainer,
                    border = BorderStroke(1.dp, NomadTheme.colors.ok.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NomadTheme.colors.ok)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = connectedServer.serverName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${connectedServer.baseUrl} · ${connectedServer.docCount} docs, ${connectedServer.packCount} packs",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "Shared items appear directly inside your Library with a corner share badge.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onRefreshRemote) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Refresh")
                            }
                            if (connectedServer.allowUploads) {
                                OutlinedButton(
                                    onClick = {
                                        uploadPicker.launch(
                                            arrayOf("application/pdf", "application/epub+zip", "text/plain", "text/markdown", "*/*")
                                        )
                                    },
                                    modifier = Modifier.testTag("field_server_push_file_button")
                                ) {
                                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Send File")
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(
                                onClick = onDisconnect,
                                modifier = Modifier.testTag("field_server_disconnect_button")
                            ) {
                                Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Disconnect", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            if (discoveredPeers.isNotEmpty()) {
                Text(
                    text = "NEARBY ON WI-FI (${discoveredPeers.size})",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                discoveredPeers.forEach { peer ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { serverAddress = peer.baseUrl }
                            .testTag("discovered_peer_${peer.host}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(peer.serviceName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    peer.baseUrl,
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Select",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = serverAddress,
                    onValueChange = { serverAddress = it },
                    label = { Text("Server IP or URL") },
                    placeholder = { Text("192.168.1.42:8765") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("field_server_address_input")
                )
                FilledTonalIconButton(
                    onClick = { showQrScanner = true },
                    modifier = Modifier.testTag("field_server_scan_qr_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = "Scan server QR code"
                    )
                }
            }

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password (if locked)") },
                leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("field_server_password_input")
            )

            if (!errorText.isNullOrBlank()) {
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = { onConnect(serverAddress, password) },
                enabled = !isConnecting && serverAddress.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("field_server_connect_submit")
            ) {
                if (isConnecting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Connecting…")
                } else {
                    Text(if (connectedServer != null) "Switch / Reconnect" else "Connect to Library")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showQrScanner) {
        QrScannerDialog(
            onQrResult = { scannedUrl ->
                serverAddress = scannedUrl
                if (password.isNotBlank() || scannedUrl.startsWith("http")) {
                    onConnect(scannedUrl, password)
                }
            },
            onDismiss = { showQrScanner = false }
        )
    }
}

/**
 * Full-screen reader dialog when opening a live remote shared document from the Library.
 */
@Composable
fun RemoteDocReaderDialog(
    detail: RemoteDocDetail,
    isSaving: Boolean,
    onSaveToDevice: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = detail.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Shared · ${detail.category} · ${detail.license}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onSaveToDevice,
                        enabled = !isSaving,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isSaving) "Saving…" else "Save")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (detail.isPdf) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Shared PDF document",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Tap Save to download it into your Library for offline reading.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(onClick = onSaveToDevice, enabled = !isSaving) {
                                    Icon(Icons.Rounded.Download, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isSaving) "Downloading…" else "Download PDF to Library")
                                }
                            }
                        }
                    } else {
                        items(detail.chunks) { chunk ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (chunk.heading.isNotBlank()) {
                                    Text(
                                        text = chunk.heading,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    text = chunk.content,
                                    fontFamily = ReadingSerifFamily,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen browser dialog for opening and searching a peer-hosted OpenZIM archive over Wi-Fi,
 * plus saving the entire .zim file locally for offline use.
 */
@Composable
fun RemoteZimBrowserDialog(
    server: RemoteServerInfo,
    pack: com.example.core.RemoteSharedPack,
    info: com.example.core.RemoteZimInfo?,
    articles: List<com.example.core.RemoteZimArticle>,
    isLoading: Boolean,
    isSaving: Boolean,
    downloadProgressPct: Int,
    onSearchArticles: (String) -> Unit,
    onSaveOffline: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchText by remember { mutableStateOf("") }
    var currentUrl by remember(info?.mainUrl, info?.indexUrl) {
        mutableStateOf(
            when {
                info?.hasMainPage == true -> info.mainUrl
                info != null -> info.indexUrl
                else -> null
            }
        )
    }
    var showIndexList by remember(info?.hasMainPage) {
        mutableStateOf(info?.hasMainPage != true)
    }
    var webViewRef by remember { mutableStateOf<android.webkit.WebView?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Close shared archive")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = pack.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append("Shared · ${pack.hostName}")
                                info?.let { append(" · ${it.articleCount} entries") }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { showIndexList = !showIndexList },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(if (showIndexList && currentUrl != null) "Reader" else "Index")
                    }
                    Button(
                        onClick = onSaveOffline,
                        enabled = !isSaving,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.padding(end = 6.dp).testTag("remote_zim_save_offline_btn")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isSaving) "${downloadProgressPct}%" else "Save Offline")
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                if (showIndexList) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OutlinedTextField(
                            value = searchText,
                            onValueChange = {
                                searchText = it
                                onSearchArticles(it)
                            },
                            placeholder = { Text("Search articles in ${pack.title}…") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                        if (isLoading && articles.isEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(10.dp))
                                Text("Loading shared archive index…", style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(articles, key = { "${it.entryIndex}_${it.url}" }) { item ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                currentUrl = item.viewUrl
                                                showIndexList = false
                                                webViewRef?.loadUrl(item.viewUrl)
                                            }
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = item.url,
                                                fontFamily = MonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val allowedHost = remember(server.baseUrl) {
                        android.net.Uri.parse(server.baseUrl).host.orEmpty()
                    }
                    val target = currentUrl ?: info?.indexUrl ?: "${server.baseUrl}/zim/${pack.id}/"
                    androidx.compose.ui.viewinterop.AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            android.webkit.WebView(ctx).apply {
                                settings.javaScriptEnabled = false
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.loadsImagesAutomatically = true
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                webViewClient = object : android.webkit.WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: android.webkit.WebView?,
                                        request: android.webkit.WebResourceRequest?
                                    ): Boolean {
                                        val reqHost = request?.url?.host.orEmpty()
                                        return reqHost != allowedHost
                                    }

                                    override fun shouldInterceptRequest(
                                        view: android.webkit.WebView?,
                                        request: android.webkit.WebResourceRequest?
                                    ): android.webkit.WebResourceResponse? {
                                        val urlStr = request?.url?.toString() ?: return null
                                        if (request.url?.host != allowedHost) {
                                            return android.webkit.WebResourceResponse(
                                                "text/plain",
                                                "utf-8",
                                                java.io.ByteArrayInputStream(ByteArray(0))
                                            )
                                        }
                                        val res = com.example.core.NomadLanClient.fetchRemoteResourceBlocking(server, urlStr)
                                            ?: return null
                                        val mimeParts = res.first.split(";")
                                        val mime = mimeParts.firstOrNull()?.trim().orEmpty().ifBlank { "text/html" }
                                        val charset = mimeParts.firstOrNull { it.contains("charset=", true) }
                                            ?.substringAfter("=")?.trim() ?: "utf-8"
                                        return android.webkit.WebResourceResponse(
                                            mime,
                                            charset,
                                            java.io.ByteArrayInputStream(res.second)
                                        )
                                    }
                                }
                                loadUrl(target)
                                webViewRef = this
                            }
                        },
                        update = { wv ->
                            webViewRef = wv
                            if (wv.url != target && !target.isBlank()) {
                                wv.loadUrl(target)
                            }
                        }
                    )
                }
            }
        }
    }
}
