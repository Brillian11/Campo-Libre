package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.FieldGuideLanguages
import com.example.data.db.DocumentChunkEntity
import com.example.data.db.KnowledgeDocEntity
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import java.io.ByteArrayInputStream

import androidx.compose.ui.platform.LocalContext

private const val LOCAL_ZIM_HOST = "nomad.local.zim"

/**
 * Hardened zero-server offline WebView implementing Phase 2's WebResourceRequest
 * interceptor pattern:
 * - Zero localhost HTTP server
 * - JavaScript disabled, zero addJavascriptInterface
 * - Strict CSP (default-src 'none'; style-src 'unsafe-inline'; img-src data:)
 * - Blocks all external network / file:// / content:// requests
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfflineWebViewReader(
    doc: KnowledgeDocEntity,
    chunks: List<DocumentChunkEntity>,
    isDark: Boolean,
    searchQuery: String,
    guideLanguageCode: String = "en",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var blockedCount by remember(doc.id) { mutableIntStateOf(0) }
    val htmlPayload = remember(doc.id, chunks, isDark, searchQuery, guideLanguageCode) {
        buildSandboxedHtml(context, doc, chunks, isDark, searchQuery, guideLanguageCode)
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                clearHistory()
                destroy()
            }
            webViewRef = null
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = NomadTheme.colors.okContainer,
            border = BorderStroke(1.dp, NomadTheme.colors.ok.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = NomadTheme.colors.ok,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "SANDBOXED ZIM WEBVIEW · JS OFF · CSP LOCKED · BLOCKED: $blockedCount",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = NomadTheme.colors.ok
                )
            }
        }

        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.apply {
                        javaScriptEnabled = false
                        allowFileAccess = false
                        allowContentAccess = false
                        blockNetworkLoads = true
                        blockNetworkImage = true
                        cacheMode = WebSettings.LOAD_NO_CACHE
                        domStorageEnabled = false
                        databaseEnabled = false
                        setSupportZoom(true)
                        builtInZoomControls = true
                        displayZoomControls = false
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView,
                            request: WebResourceRequest
                        ): WebResourceResponse? {
                            val host = request.url.host
                            if (host == LOCAL_ZIM_HOST && request.url.path == "/article/${doc.id}") {
                                return WebResourceResponse(
                                    "text/html",
                                    "UTF-8",
                                    200,
                                    "OK",
                                    mapOf(
                                        "Content-Security-Policy" to "default-src 'none'; style-src 'unsafe-inline'; img-src data:;"
                                    ),
                                    ByteArrayInputStream(htmlPayload.toByteArray(Charsets.UTF_8))
                                )
                            }
                            blockedCount++
                            return WebResourceResponse(
                                "text/plain",
                                "UTF-8",
                                403,
                                "Blocked by Campo Libre Air-Gap",
                                emptyMap(),
                                ByteArrayInputStream(ByteArray(0))
                            )
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest
                        ): Boolean {
                            if (request.url.host != LOCAL_ZIM_HOST) {
                                blockedCount++
                                return true
                            }
                            return false
                        }
                    }
                    loadUrl("https://$LOCAL_ZIM_HOST/article/${doc.id}")
                    webViewRef = this
                }
            },
            update = { webView ->
                webView.loadDataWithBaseURL(
                    "https://$LOCAL_ZIM_HOST/",
                    htmlPayload,
                    "text/html",
                    "UTF-8",
                    null
                )
            }
        )
    }
}

private fun escapeHtml(text: String): String = text
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")

private fun highlightQuery(escapedText: String, query: String): String {
    val clean = query.trim()
    if (clean.length < 2) return escapedText
    val regex = Regex(Regex.escape(escapeHtml(clean)), RegexOption.IGNORE_CASE)
    return regex.replace(escapedText) { match ->
        """<mark>${match.value}</mark>"""
    }
}

private val webFigureRegex = Regex("""^\[figure:([a-zA-Z0-9_]+)\|([^\]]*)\]$""")
private val webStepRegex = Regex("""^(\d{1,2})\.\s+(.+)$""")

private fun buildSandboxedHtml(
    context: android.content.Context,
    doc: KnowledgeDocEntity,
    chunks: List<DocumentChunkEntity>,
    isDark: Boolean,
    searchQuery: String,
    guideLanguageCode: String
): String {
    val langOpt = FieldGuideLanguages.optionFor(
        if (doc.sourceKind == "FIELD_GUIDE") guideLanguageCode else "en"
    )
    val htmlDir = if (langOpt.code == "ar") "rtl" else "ltr"
    val bg = if (isDark) "#111514" else "#FAF7F1"
    val fg = if (isDark) "#EDE8DC" else "#171C1A"
    val muted = if (isDark) "#ABA99E" else "#4F5955"
    val accent = if (isDark) "#E89D3C" else "#A8640E"
    val border = if (isDark) "#28322F" else "#D9D0BE"
    val card = if (isDark) "#1A2220" else "#ECE6D8"
    val markBg = if (isDark) "#573B12" else "#F8DFBB"
    val warnBorder = if (isDark) "#E46A5B" else "#B42318"
    val okBorder = if (isDark) "#6FB387" else "#236942"

    val bodySections = chunks.joinToString("\n") { chunk ->
        val rawBody = chunk.content.replace(Regex("^#+\\s*.*\\n?", RegexOption.MULTILINE), "").trim()
            .ifBlank { chunk.content }
        val headingHtml = highlightQuery(escapeHtml(chunk.heading), searchQuery)
        val linesHtml = rawBody.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n") { line ->
                val fig = webFigureRegex.matchEntire(line)
                val step = webStepRegex.matchEntire(line)
                when {
                    fig != null -> FieldGuideDiagramRegistry.getWebFigureHtml(
                        context = context,
                        key = fig.groupValues[1],
                        caption = fig.groupValues[2],
                        isDark = isDark
                    )
                    line.startsWith("WARNING:", ignoreCase = true) -> {
                        val content = highlightQuery(escapeHtml(line.substringAfter(":").trim()), searchQuery)
                        """<div class="callout warn"><strong>${escapeHtml(langOpt.warningLabel)}</strong><div>$content</div></div>"""
                    }
                    line.startsWith("CHECKLIST:", ignoreCase = true) -> {
                        val content = highlightQuery(escapeHtml(line.substringAfter(":").trim()), searchQuery)
                        """<div class="callout check"><strong>${escapeHtml(langOpt.checklistLabel)}</strong><div>$content</div></div>"""
                    }
                    line.startsWith("TIP:", ignoreCase = true) -> {
                        val content = highlightQuery(escapeHtml(line.substringAfter(":").trim()), searchQuery)
                        """<div class="callout tip"><strong>${escapeHtml(langOpt.tipLabel)}</strong><div>$content</div></div>"""
                    }
                    step != null -> {
                        val num = step.groupValues[1].padStart(2, '0')
                        val body = highlightQuery(escapeHtml(step.groupValues[2]), searchQuery)
                        """<div class="step"><span class="step-num">$num</span><span>$body</span></div>"""
                    }
                    else -> "<p>${highlightQuery(escapeHtml(line), searchQuery)}</p>"
                }
            }
        """
        <section>
          <h2>$headingHtml</h2>
          $linesHtml
        </section>
        """.trimIndent()
    }

    return """
        <!DOCTYPE html>
        <html lang="${langOpt.code}" dir="$htmlDir">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; img-src data:;" />
          <style>
            * { box-sizing: border-box; }
            body {
              margin: 0;
              padding: 18px 20px 36px 20px;
              background: $bg;
              color: $fg;
              font-family: Georgia, serif;
              line-height: 1.68;
              font-size: 16px;
            }
            .callout {
              margin: 10px 0;
              padding: 10px 12px;
              border-radius: 8px;
              border-left: 4px solid $accent;
              background: $card;
              font-family: sans-serif;
              font-size: 14px;
            }
            .callout.warn { border-left-color: $warnBorder; }
            .callout.check { border-left-color: $okBorder; }
            .callout strong {
              display: block;
              font-family: monospace;
              font-size: 11px;
              letter-spacing: 0.06em;
              margin-bottom: 4px;
              color: $accent;
            }
            .callout.warn strong { color: $warnBorder; }
            .callout.check strong { color: $okBorder; }
            .step {
              display: flex;
              gap: 10px;
              align-items: flex-start;
              margin: 8px 0;
            }
            .step-num {
              font-family: monospace;
              font-size: 12px;
              font-weight: bold;
              padding: 2px 7px;
              border-radius: 6px;
              border: 1px solid $accent;
              color: $accent;
              flex-shrink: 0;
              margin-top: 2px;
            }
            header {
              padding: 12px 14px;
              margin-bottom: 18px;
              border: 1px solid $border;
              border-radius: 10px;
              background: $card;
              font-family: sans-serif;
            }
            .kicker {
              font-size: 11px;
              letter-spacing: 0.08em;
              text-transform: uppercase;
              color: $accent;
              margin-bottom: 4px;
            }
            h1 {
              margin: 0 0 6px 0;
              font-size: 22px;
              line-height: 1.25;
              color: $fg;
            }
            .meta {
              font-size: 12px;
              color: $muted;
              font-family: monospace;
            }
            section {
              padding-bottom: 14px;
              margin-bottom: 16px;
              border-bottom: 1px solid $border;
            }
            h2 {
              margin: 0 0 8px 0;
              font-size: 17px;
              font-family: sans-serif;
              color: $accent;
            }
            p {
              margin: 0 0 10px 0;
            }
            mark {
              background: $markBg;
              color: $fg;
              padding: 0 3px;
              border-radius: 4px;
            }
          </style>
        </head>
        <body>
          <header>
            <div class="kicker">${escapeHtml(doc.category)} · Offline ZIM Preview</div>
            <h1>${escapeHtml(doc.title)}</h1>
            <div class="meta">License: ${escapeHtml(doc.license)} · ${chunks.size} indexed passages</div>
          </header>
          $bodySections
        </body>
        </html>
    """.trimIndent()
}
