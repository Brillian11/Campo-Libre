package com.example.ui.components

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.core.CapturedMediaItem
import com.example.core.FieldMediaType
import com.example.core.FieldPhotoStorage
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full-screen in-camera preview gallery opened from the thumbnail button left of the shutter.
 * Supports browsing photos & videos, inline VideoView playback, sharing, deleting, and
 * pinning or logging SITREPs from captured field photos.
 */
@Composable
fun FieldMediaPreviewDialog(
    items: List<CapturedMediaItem>,
    initialIndex: Int = 0,
    onDeleteItem: (CapturedMediaItem) -> Unit,
    onPinPhoto: (CapturedMediaItem) -> Unit,
    onLogSitrep: (CapturedMediaItem) -> Unit,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedIdx by remember(items.size) {
        mutableIntStateOf(initialIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    }
    val active = items.getOrNull(selectedIdx)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = Color.Black
        ) {
            if (active == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "No field captures yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Button(onClick = onDismiss) { Text("Back to Camera") }
                    }
                }
                return@Surface
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("media_preview_close_btn")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        val stamp = remember(active.timestampMs) {
                            SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date(active.timestampMs))
                        }
                        Text(
                            text = active.file.name,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val mb = "%.1f MB".format(Locale.US, active.sizeBytes / (1024.0 * 1024.0))
                        Text(
                            text = "$stamp · $mb · ${if (active.type == FieldMediaType.VIDEO) "VIDEO" else "PHOTO"}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8),
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                val contentUri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    active.file
                                )
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = if (active.type == FieldMediaType.VIDEO) "video/mp4" else "image/jpeg"
                                    putExtra(Intent.EXTRA_STREAM, contentUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(share, "Share field capture"))
                            }.onFailure {
                                onNotify("Unable to share file: ${it.message}")
                            }
                        },
                        modifier = Modifier.testTag("media_preview_share_btn")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share capture", tint = Color.White)
                    }
                    IconButton(
                        onClick = { onDeleteItem(active) },
                        modifier = Modifier.testTag("media_preview_delete_btn")
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete capture", tint = Color(0xFFF87171))
                    }
                }

                // Main photo/video stage
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (active.type == FieldMediaType.VIDEO) {
                        androidx.compose.runtime.key(active.file.absolutePath) {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        tag = active.file.absolutePath
                                        val controller = MediaController(ctx)
                                        controller.setAnchorView(this)
                                        setMediaController(controller)
                                        setVideoPath(active.file.absolutePath)
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = false
                                            start()
                                        }
                                    }
                                },
                                update = { vv ->
                                    if (vv.tag != active.file.absolutePath) {
                                        vv.tag = active.file.absolutePath
                                        vv.setVideoPath(active.file.absolutePath)
                                        vv.start()
                                    }
                                },
                                onRelease = { vv ->
                                    runCatching { vv.stopPlayback() }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        var fullBmp by remember(active.file.absolutePath) { mutableStateOf<Bitmap?>(null) }
                        LaunchedEffect(active.file.absolutePath) {
                            fullBmp = withContext(Dispatchers.IO) {
                                runCatching {
                                    BitmapFactory.decodeFile(active.file.absolutePath)
                                }.getOrNull()
                            }
                        }
                        val bmp = fullBmp
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Captured field photo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            CircularProgressIndicator(color = Color(0xFFF59E0B))
                        }
                    }
                }

                // Action row for photos
                if (active.type == FieldMediaType.PHOTO) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onPinPhoto(active) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("media_preview_pin_btn")
                        ) {
                            Icon(Icons.Rounded.PinDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pin to Map", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = { onLogSitrep(active) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("media_preview_sitrep_btn")
                        ) {
                            Icon(Icons.Rounded.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Log SITREP", maxLines = 1)
                        }
                    }
                }

                // Bottom filmstrip
                if (items.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0A0E0D))
                    ) {
                        itemsIndexed(items, key = { _, it -> it.file.absolutePath }) { idx, item ->
                            FilmstripThumb(
                                item = item,
                                selected = idx == selectedIdx,
                                onClick = { selectedIdx = idx }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilmstripThumb(
    item: CapturedMediaItem,
    selected: Boolean,
    onClick: () -> Unit
) {
    var thumb by remember(item.file.absolutePath) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(item.file.absolutePath) {
        thumb = withContext(Dispatchers.IO) { FieldPhotoStorage.loadThumbnail(item, maxSidePx = 120) }
    }
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1E293B))
            .border(
                BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) Color(0xFFF59E0B) else Color.White.copy(alpha = 0.25f)),
                RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
    ) {
        val bmp = thumb
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = if (item.type == FieldMediaType.VIDEO) "Video thumbnail" else "Photo thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (item.type == FieldMediaType.VIDEO) {
            Icon(
                Icons.Rounded.Videocam,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.7f),
                modifier = Modifier
                    .size(22.dp)
                    .align(Alignment.Center)
            )
        }
        if (item.type == FieldMediaType.VIDEO) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .size(18.dp)
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.padding(1.dp)
                )
            }
        }
    }
}
