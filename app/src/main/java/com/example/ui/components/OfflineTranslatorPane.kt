package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.DictionaryEntry
import com.example.core.ImportedDictionaryMeta
import com.example.core.IpRegionDetection
import com.example.core.OfflineDictionaryEngine
import com.example.core.OfflineTranslationResult
import com.example.core.OfflineTranslatorEngine
import com.example.core.TranslatorLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OfflineTranslatorPane() {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    val savedPair = remember { OfflineTranslatorEngine.loadPair(context) }
    var sourceLangCode by rememberSaveable { mutableStateOf(savedPair.first) }
    var targetLangCode by rememberSaveable { mutableStateOf(savedPair.second) }
    var query by rememberSaveable { mutableStateOf("") }

    var showSourceMenu by remember { mutableStateOf(false) }
    var showTargetMenu by remember { mutableStateOf(false) }
    var showManageSheet by remember { mutableStateOf(false) }

    val downloadedModels by OfflineTranslatorEngine.downloadedLangs.collectAsStateWithLifecycle()
    val downloadingLangs by OfflineTranslatorEngine.downloadingLangs.collectAsStateWithLifecycle()
    val downloadProgress by OfflineTranslatorEngine.downloadProgress.collectAsStateWithLifecycle()
    val ipRegion by OfflineTranslatorEngine.ipRegion.collectAsStateWithLifecycle()

    var importedDicts by remember { mutableStateOf<List<ImportedDictionaryMeta>>(emptyList()) }
    var history by remember { mutableStateOf(OfflineTranslatorEngine.loadHistory(context)) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var dictEntries by remember { mutableStateOf<List<DictionaryEntry>>(emptyList()) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var translationResult by remember { mutableStateOf<OfflineTranslationResult?>(null) }
    var translationError by remember { mutableStateOf<String?>(null) }
    var isTranslating by remember { mutableStateOf(false) }
    var isLookingUp by remember { mutableStateOf(false) }

    var tappedWord by remember { mutableStateOf<String?>(null) }
    var tappedWordLang by remember { mutableStateOf(sourceLangCode) }
    var tappedWordEntries by remember { mutableStateOf<List<DictionaryEntry>>(emptyList()) }
    var tappedWordGloss by remember { mutableStateOf<String?>(null) }
    var isLookingUpTappedWord by remember { mutableStateOf(false) }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                runCatching {
                    instance?.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                }
            }
        }
        instance
    }
    DisposableEffect(tts) {
        onDispose {
            runCatching {
                tts.stop()
                tts.shutdown()
            }
        }
    }

    fun speak(text: String, langCode: String) {
        if (text.isBlank()) return
        if (!ttsReady) {
            statusMessage = "Speech engine unavailable — check Android Text-to-Speech settings"
            return
        }
        val res = runCatching {
            val langRes = tts.setLanguage(Locale.forLanguageTag(langCode))
            if (langRes < TextToSpeech.LANG_AVAILABLE) {
                tts.setLanguage(Locale.US)
            }
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nomad_translator")
        }.getOrDefault(TextToSpeech.ERROR)
        if (res == TextToSpeech.ERROR) {
            statusMessage = "Voice playback unavailable for $langCode"
        }
    }

    fun copyToClipboard(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Translation", text))
        statusMessage = "Copied"
    }

    fun downloadLanguage(code: String) {
        if (code == "en" || code in downloadingLangs) return
        scope.launch {
            val res = OfflineTranslatorEngine.downloadLanguageModel(code, context = context)
            if (res.isFailure) {
                statusMessage = res.exceptionOrNull()?.message ?: "Download failed"
            }
        }
    }

    val importDictLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                var okCount = 0
                uris.forEach { uri ->
                    OfflineDictionaryEngine.importDictionaryFile(context, uri).onSuccess { okCount++ }
                }
                importedDicts = OfflineDictionaryEngine.listImportedDictionaries(context)
                statusMessage = if (okCount > 0) "Imported $okCount dictionary file(s)" else "Import failed"
            }
        }
    }

    LaunchedEffect(Unit) {
        OfflineTranslatorEngine.loadCachedIpRegion(context)
        OfflineTranslatorEngine.getDownloadedLanguageCodes()
        importedDicts = OfflineDictionaryEngine.listImportedDictionaries(context)
        val detected = OfflineTranslatorEngine.autoDownloadLocalPackByIp(context)
        if (detected != null && !OfflineTranslatorEngine.hasUserSelectedPair(context) && query.isBlank()) {
            val updatedPair = OfflineTranslatorEngine.loadPair(context)
            sourceLangCode = updatedPair.first
            targetLangCode = updatedPair.second
        }
    }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            delay(4200L)
            statusMessage = null
        }
    }

    val words = remember(query) { OfflineDictionaryEngine.tokenizeSentence(query) }
    val wordCount = words.size
    val dictionaryFirst = wordCount <= 2

    val srcLang = remember(sourceLangCode) { OfflineTranslatorEngine.findLanguage(sourceLangCode) }
    val tgtLang = remember(targetLangCode) { OfflineTranslatorEngine.findLanguage(targetLangCode) }
    val pairReadyOffline = (sourceLangCode == "en" || sourceLangCode in downloadedModels) &&
        (targetLangCode == "en" || targetLangCode in downloadedModels)
    val pairDownloadingCode = when {
        sourceLangCode in downloadingLangs -> sourceLangCode
        targetLangCode in downloadingLangs -> targetLangCode
        else -> null
    }
    val pairDownloadingPct = pairDownloadingCode?.let { downloadProgress[it] ?: 0 }

    fun triggerLookupAndTranslate(input: String, recordHistory: Boolean) {
        val trimmed = input.trim()
        if (trimmed.isBlank()) {
            dictEntries = emptyList()
            suggestions = emptyList()
            translationResult = null
            translationError = null
            tappedWord = null
            tappedWordEntries = emptyList()
            tappedWordGloss = null
            return
        }
        if (recordHistory) {
            history = OfflineTranslatorEngine.pushHistory(context, trimmed)
        }
        scope.launch {
            isLookingUp = true
            dictEntries = OfflineDictionaryEngine.lookup(context, trimmed, preferredLang = sourceLangCode)
            suggestions = if (dictEntries.isEmpty() && OfflineDictionaryEngine.tokenizeSentence(trimmed).size <= 2) {
                OfflineDictionaryEngine.suggest(context, trimmed)
            } else emptyList()
            isLookingUp = false
        }
        scope.launch {
            isTranslating = true
            translationError = null
            val res = OfflineTranslatorEngine.translateOffline(trimmed, sourceLangCode, targetLangCode)
            res.onSuccess {
                translationResult = it
                translationError = null
            }.onFailure { err ->
                translationResult = null
                translationError = err.message ?: "Unavailable offline"
            }
            isTranslating = false
        }
    }

    LaunchedEffect(query, sourceLangCode, targetLangCode, downloadedModels) {
        tappedWord = null
        tappedWordEntries = emptyList()
        tappedWordGloss = null
        if (query.isBlank()) {
            dictEntries = emptyList()
            suggestions = emptyList()
            translationResult = null
            translationError = null
            return@LaunchedEffect
        }
        delay(280L)
        triggerLookupAndTranslate(query, recordHistory = false)
    }

    fun inspectWord(rawWord: String, preferSourceLang: Boolean) {
        val token = OfflineDictionaryEngine.normalizeToken(rawWord)
        if (token.isBlank()) return
        val wordSrc = if (preferSourceLang) sourceLangCode else targetLangCode
        val wordTgt = if (preferSourceLang) targetLangCode else sourceLangCode
        tappedWord = token
        tappedWordLang = wordSrc
        isLookingUpTappedWord = true
        scope.launch {
            val found = OfflineDictionaryEngine.lookup(context, token, preferredLang = wordSrc)
            val gloss = OfflineTranslatorEngine.translateOffline(token, wordSrc, wordTgt)
                .getOrNull()?.translatedText
            // Guard against stale async result if user tapped another word
            if (tappedWord == token) {
                tappedWordEntries = found
                tappedWordGloss = gloss
                isLookingUpTappedWord = false
            }
        }
    }

    fun downloadMissingPairModels() {
        val missing = buildList {
            if (sourceLangCode != "en" && sourceLangCode !in downloadedModels) add(sourceLangCode)
            if (targetLangCode != "en" && targetLangCode !in downloadedModels) add(targetLangCode)
        }
        if (missing.isEmpty()) return
        scope.launch {
            var failedMsg: String? = null
            for (code in missing) {
                OfflineTranslatorEngine.downloadLanguageModel(code, context = context).onFailure { err ->
                    failedMsg = err.message ?: "Download failed"
                }
            }
            if (failedMsg != null) {
                statusMessage = failedMsg
            } else if (query.isNotBlank()) {
                triggerLookupAndTranslate(query, recordHistory = false)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("offline_translator_pane"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Language pair bar + Pack icon button next to language dropdown
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LanguageSelectorButton(
                        lang = srcLang,
                        downloadedModels = downloadedModels,
                        downloadingLangs = downloadingLangs,
                        downloadProgress = downloadProgress,
                        expanded = showSourceMenu,
                        onExpand = { showSourceMenu = true },
                        onDismiss = { showSourceMenu = false },
                        onSelect = { code ->
                            showSourceMenu = false
                            if (code == targetLangCode) targetLangCode = sourceLangCode
                            sourceLangCode = code
                            OfflineTranslatorEngine.savePair(context, sourceLangCode, targetLangCode, userInitiated = true)
                            if (code != "en" && code !in downloadedModels) {
                                downloadLanguage(code)
                            }
                        },
                        onDownloadLang = { code -> downloadLanguage(code) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("translator_source_lang")
                    )

                    IconButton(
                        onClick = {
                            val oldSrc = sourceLangCode
                            sourceLangCode = targetLangCode
                            targetLangCode = oldSrc
                            OfflineTranslatorEngine.savePair(context, sourceLangCode, targetLangCode, userInitiated = true)
                        },
                        modifier = Modifier.testTag("translator_swap_langs")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Swap languages",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    LanguageSelectorButton(
                        lang = tgtLang,
                        downloadedModels = downloadedModels,
                        downloadingLangs = downloadingLangs,
                        downloadProgress = downloadProgress,
                        expanded = showTargetMenu,
                        onExpand = { showTargetMenu = true },
                        onDismiss = { showTargetMenu = false },
                        onSelect = { code ->
                            showTargetMenu = false
                            if (code == sourceLangCode) sourceLangCode = targetLangCode
                            targetLangCode = code
                            OfflineTranslatorEngine.savePair(context, sourceLangCode, targetLangCode, userInitiated = true)
                            if (code != "en" && code !in downloadedModels) {
                                downloadLanguage(code)
                            }
                        },
                        onDownloadLang = { code -> downloadLanguage(code) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("translator_target_lang")
                    )

                    IconButton(
                        onClick = { showManageSheet = true },
                        modifier = Modifier.testTag("translator_manage_models_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = "Language packs",
                            tint = if (pairReadyOffline) NomadTheme.colors.ok else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Translation form with Translate icon
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Type a word or sentence…") },
                    leadingIcon = { Icon(Icons.Rounded.Translate, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = { query = "" },
                                modifier = Modifier.testTag("translator_clear_input")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear input")
                            }
                        }
                    },
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            focusManager.clearFocus()
                            triggerLookupAndTranslate(query, recordHistory = true)
                        }
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("translator_search_input")
                )

                if (downloadingLangs.isNotEmpty()) {
                    val activeCode = downloadingLangs.first()
                    val activeName = OfflineTranslatorEngine.findLanguage(activeCode).name
                    val pct = downloadProgress[activeCode] ?: 0
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        CircularProgressWithPercent(pct = pct, circleSize = 18.dp)
                        Text(
                            text = activeName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = statusMessage!!,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        if (query.isBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Examples",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "rumah" to "id",
                                "resilient" to "en",
                                "triage" to "en",
                                "Saya mau pergi ke rumah" to "id",
                                "The meeting was postponed due to rain" to "en"
                            ).forEach { (sample, lang) ->
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (lang == "id") {
                                                sourceLangCode = "id"
                                                targetLangCode = "en"
                                            } else {
                                                sourceLangCode = "en"
                                                targetLangCode = "id"
                                            }
                                            OfflineTranslatorEngine.savePair(
                                                context,
                                                sourceLangCode,
                                                targetLangCode,
                                                userInitiated = true
                                            )
                                            query = sample
                                            history = OfflineTranslatorEngine.pushHistory(context, sample)
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Text(
                                        text = sample,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (history.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.History,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Recent",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                TextButton(onClick = {
                                    OfflineTranslatorEngine.clearHistory(context)
                                    history = emptyList()
                                }) {
                                    Text("Clear")
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                history.forEach { itemText ->
                                    Surface(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { query = itemText },
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = itemText,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (dictionaryFirst) {
                item(key = "dict_primary") {
                    DictionaryResultSection(
                        headword = OfflineDictionaryEngine.normalizeToken(query).ifBlank { query.trim() },
                        headwordLangCode = sourceLangCode,
                        entries = dictEntries,
                        suggestions = suggestions,
                        isLoading = isLookingUp,
                        quickTranslation = translationResult?.translatedText,
                        onSpeak = { text, lang -> speak(text, lang.ifBlank { sourceLangCode }) },
                        onPickWord = { picked -> query = picked }
                    )
                }
                item(key = "trans_secondary") {
                    TranslationResultCard(
                        isCompact = true,
                        sourceText = query,
                        srcLang = srcLang,
                        tgtLang = tgtLang,
                        result = translationResult,
                        error = translationError,
                        isLoading = isTranslating,
                        isDownloading = pairDownloadingCode != null || downloadingLangs.isNotEmpty(),
                        downloadingPct = pairDownloadingPct,
                        pairReadyOffline = pairReadyOffline,
                        onDownloadPair = { downloadMissingPairModels() },
                        onCopy = { copyToClipboard(it) },
                        onSpeak = { text -> speak(text, targetLangCode) },
                        onTapWord = { w, isSrc -> inspectWord(w, isSrc) },
                        showTappableWords = false
                    )
                }
            } else {
                item(key = "trans_primary") {
                    TranslationResultCard(
                        isCompact = false,
                        sourceText = query,
                        srcLang = srcLang,
                        tgtLang = tgtLang,
                        result = translationResult,
                        error = translationError,
                        isLoading = isTranslating,
                        isDownloading = pairDownloadingCode != null || downloadingLangs.isNotEmpty(),
                        downloadingPct = pairDownloadingPct,
                        pairReadyOffline = pairReadyOffline,
                        onDownloadPair = { downloadMissingPairModels() },
                        onCopy = { copyToClipboard(it) },
                        onSpeak = { text -> speak(text, targetLangCode) },
                        onTapWord = { w, isSrc -> inspectWord(w, isSrc) },
                        showTappableWords = true
                    )
                }

                item(key = "tapped_word_lookup") {
                    AnimatedVisibility(
                        visible = tappedWord != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        val activeWord = tappedWord ?: return@AnimatedVisibility
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "\"$activeWord\"",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row {
                                    TextButton(onClick = { query = activeWord }) {
                                        Text("Open")
                                    }
                                    TextButton(onClick = { tappedWord = null }) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                            DictionaryResultSection(
                                headword = activeWord,
                                headwordLangCode = tappedWordLang,
                                entries = tappedWordEntries,
                                suggestions = emptyList(),
                                isLoading = isLookingUpTappedWord,
                                quickTranslation = tappedWordGloss,
                                onSpeak = { text, lang -> speak(text, lang.ifBlank { tappedWordLang }) },
                                onPickWord = { picked -> inspectWord(picked, tappedWordLang == sourceLangCode) }
                            )
                        }
                    }
                }

                if (dictEntries.isNotEmpty()) {
                    item(key = "dict_exact_secondary") {
                        DictionaryResultSection(
                            headword = OfflineDictionaryEngine.normalizeToken(query).ifBlank { query.trim() },
                            headwordLangCode = sourceLangCode,
                            entries = dictEntries,
                            suggestions = emptyList(),
                            isLoading = false,
                            quickTranslation = null,
                            onSpeak = { text, lang -> speak(text, lang.ifBlank { sourceLangCode }) },
                            onPickWord = { picked -> query = picked }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showManageSheet) {
        ModalBottomSheet(
            onDismissRequest = { showManageSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            ManageOfflinePacksSheet(
                downloadedModels = downloadedModels,
                downloadingLangs = downloadingLangs,
                downloadProgress = downloadProgress,
                ipRegion = ipRegion,
                importedDicts = importedDicts,
                onDownloadLang = { code -> downloadLanguage(code) },
                onDeleteLang = { code ->
                    scope.launch {
                        OfflineTranslatorEngine.deleteLanguageModel(code, context = context)
                        statusMessage = "Removed ${OfflineTranslatorEngine.findLanguage(code).name}"
                    }
                },
                onImportDict = {
                    importDictLauncher.launch(arrayOf("*/*"))
                },
                onDeleteDict = { fileName ->
                    OfflineDictionaryEngine.deleteImportedDictionary(context, fileName)
                    importedDicts = OfflineDictionaryEngine.listImportedDictionaries(context)
                }
            )
        }
    }
}

@Composable
private fun CircularProgressWithPercent(
    pct: Int,
    circleSize: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        CircularProgressIndicator(
            progress = { (pct.coerceIn(0, 100) / 100f) },
            modifier = Modifier.size(circleSize),
            strokeWidth = 2.2.dp
        )
        Text(
            text = "${pct.coerceIn(0, 100)}%",
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun LanguageSelectorButton(
    lang: TranslatorLanguage,
    downloadedModels: Set<String>,
    downloadingLangs: Set<String>,
    downloadProgress: Map<String, Int>,
    expanded: Boolean,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onDownloadLang: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDownloaded = lang.code == "en" || lang.code in downloadedModels
    val isDownloading = lang.code in downloadingLangs
    val activePct = downloadProgress[lang.code] ?: 0

    Box(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onExpand),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = lang.name,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isDownloading) {
                    CircularProgressWithPercent(pct = activePct, circleSize = 14.dp)
                } else if (isDownloaded) {
                    Icon(
                        imageVector = Icons.Rounded.DownloadDone,
                        contentDescription = "Downloaded",
                        tint = NomadTheme.colors.ok,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Choose language",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier
                .widthIn(min = 240.dp)
                .heightIn(max = 380.dp)
        ) {
            OfflineTranslatorEngine.supportedLanguages.forEach { option ->
                val optDownloaded = option.code == "en" || option.code in downloadedModels
                val optDownloading = option.code in downloadingLangs
                val optPct = downloadProgress[option.code] ?: 0

                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = option.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (optDownloaded) {
                                Icon(
                                    imageVector = Icons.Rounded.DownloadDone,
                                    contentDescription = "Downloaded",
                                    tint = NomadTheme.colors.ok,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    trailingIcon = {
                        when {
                            optDownloading -> {
                                CircularProgressWithPercent(pct = optPct, circleSize = 18.dp)
                            }
                            !optDownloaded -> {
                                IconButton(
                                    onClick = { onDownloadLang(option.code) },
                                    modifier = Modifier.testTag("dropdown_download_${option.code}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = "Download ${option.name}",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    },
                    onClick = { onSelect(option.code) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DictionaryResultSection(
    headword: String,
    headwordLangCode: String,
    entries: List<DictionaryEntry>,
    suggestions: List<String>,
    isLoading: Boolean,
    quickTranslation: String?,
    onSpeak: (String, String) -> Unit,
    onPickWord: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("translator_dictionary_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Dictionary",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }

            if (isLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text("Searching…", style = MaterialTheme.typography.bodySmall)
                }
            } else if (entries.isEmpty()) {
                val gloss = quickTranslation?.trim().orEmpty()
                if (gloss.isNotBlank() && headword.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = headword,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = headwordLangCode.uppercase(),
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { onSpeak(headword, headwordLangCode) },
                            modifier = Modifier.testTag("dict_bilingual_speak_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Pronounce $headword",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NomadTheme.colors.okContainer
                    ) {
                        Text(
                            text = "→ $gloss",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = NomadTheme.colors.ok,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Text(
                        text = "Bilingual offline match · Import a .json, .tsv, or StarDict pack for detailed definitions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "No dictionary entry",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (suggestions.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suggestions.forEach { hint ->
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onPickWord(hint) },
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = hint,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                entries.forEachIndexed { idx, entry ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = entry.headword,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = entry.partOfSpeech,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (entry.pronunciation.isNotBlank()) {
                                    Text(
                                        text = entry.pronunciation,
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onSpeak(entry.headword, entry.languageCode) },
                                modifier = Modifier.testTag("dict_speak_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Pronounce ${entry.headword}",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        val glossText = quickTranslation?.takeIf { it.isNotBlank() } ?: entry.quickGloss
                        if (glossText.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = NomadTheme.colors.okContainer
                            ) {
                                Text(
                                    text = "→ $glossText",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = NomadTheme.colors.ok,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        entry.definitions.forEachIndexed { defIdx, def ->
                            Text(
                                text = "${defIdx + 1}. $def",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        if (entry.examples.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                entry.examples.forEach { ex ->
                                    Text(
                                        text = "\"$ex\"",
                                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (entry.synonyms.isNotEmpty()) {
                            WordChipRow(
                                label = "Synonyms",
                                words = entry.synonyms,
                                onWordClick = onPickWord
                            )
                        }
                        if (entry.antonyms.isNotEmpty()) {
                            WordChipRow(
                                label = "Antonyms",
                                words = entry.antonyms,
                                onWordClick = onPickWord
                            )
                        }
                        if (entry.inflections.isNotEmpty()) {
                            Text(
                                text = "Forms: ${entry.inflections.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (entry.etymology.isNotBlank()) {
                            Text(
                                text = "Origin: ${entry.etymology}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordChipRow(
    label: String,
    words: List<String>,
    onWordClick: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            words.forEach { w ->
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onWordClick(w) },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = w,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TranslationResultCard(
    isCompact: Boolean,
    sourceText: String,
    srcLang: TranslatorLanguage,
    tgtLang: TranslatorLanguage,
    result: OfflineTranslationResult?,
    error: String?,
    isLoading: Boolean,
    isDownloading: Boolean,
    downloadingPct: Int?,
    pairReadyOffline: Boolean,
    onDownloadPair: () -> Unit,
    onCopy: (String) -> Unit,
    onSpeak: (String) -> Unit,
    onTapWord: (word: String, isSource: Boolean) -> Unit,
    showTappableWords: Boolean
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("translator_sentence_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = null,
                        tint = NomadTheme.colors.info,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "${srcLang.code.uppercase()} → ${tgtLang.code.uppercase()}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
                if (result != null) {
                    Row {
                        IconButton(onClick = { onSpeak(result.translatedText) }) {
                            Icon(
                                Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Speak translation",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = { onCopy(result.translatedText) }) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "Copy translation",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            when {
                isLoading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text("Translating…", style = MaterialTheme.typography.bodySmall)
                    }
                }
                result != null -> {
                    Text(
                        text = result.translatedText,
                        style = if (isCompact) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        else MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Medium)
                    )
                }
                !pairReadyOffline -> {
                    Button(
                        onClick = onDownloadPair,
                        enabled = !isDownloading,
                        modifier = Modifier.testTag("translator_download_pair_button")
                    ) {
                        if (isDownloading) {
                            val pct = (downloadingPct ?: 0).coerceIn(0, 100)
                            CircularProgressIndicator(
                                progress = { pct / 100f },
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Downloading $pct%")
                        } else {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download Pack")
                        }
                    }
                }
                else -> {
                    Text(
                        text = error ?: "Translation unavailable",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (showTappableWords) {
                val sourceTokens = OfflineDictionaryEngine.tokenizeSentence(sourceText)
                if (sourceTokens.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        sourceTokens.forEach { token ->
                            TappableSentenceWordChip(
                                word = token,
                                accent = false,
                                onClick = { onTapWord(token, true) }
                            )
                        }
                    }
                }
                val translatedTokens = result?.translatedText
                    ?.let { OfflineDictionaryEngine.tokenizeSentence(it) }
                    .orEmpty()
                if (translatedTokens.isNotEmpty() && result?.translatedText != sourceText) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        translatedTokens.forEach { token ->
                            TappableSentenceWordChip(
                                word = token,
                                accent = true,
                                onClick = { onTapWord(token, false) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TappableSentenceWordChip(
    word: String,
    accent: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (accent) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            if (accent) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Text(
            text = word,
            style = MaterialTheme.typography.labelMedium,
            color = if (accent) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun ManageOfflinePacksSheet(
    downloadedModels: Set<String>,
    downloadingLangs: Set<String>,
    downloadProgress: Map<String, Int>,
    ipRegion: IpRegionDetection?,
    importedDicts: List<ImportedDictionaryMeta>,
    onDownloadLang: (String) -> Unit,
    onDeleteLang: (String) -> Unit,
    onImportDict: () -> Unit,
    onDeleteDict: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Offline Packs",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                if (ipRegion != null && ipRegion.countryCode.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "Local: ${ipRegion.countryCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onImportDict,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("translator_import_dict_button")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Import Dictionary (.json, .tsv, .idx/.dict)")
            }
        }

        if (importedDicts.isNotEmpty()) {
            item {
                Text(
                    text = "Dictionaries",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            items(importedDicts, key = { it.fileName }) { meta ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(meta.fileName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${meta.formatLabel} · ${meta.entryCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteDict(meta.fileName) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete dictionary ${meta.fileName}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        item {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Languages",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }

        items(OfflineTranslatorEngine.supportedLanguages.filter { it.code != "en" }, key = { it.code }) { lang ->
            val downloaded = lang.code in downloadedModels
            val downloading = lang.code in downloadingLangs
            val pct = downloadProgress[lang.code] ?: 0
            val isIpLocal = ipRegion?.languageCode == lang.code
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(lang.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                            if (downloaded) {
                                Icon(
                                    imageVector = Icons.Rounded.DownloadDone,
                                    contentDescription = "Downloaded",
                                    tint = NomadTheme.colors.ok,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (isIpLocal) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "Local",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = lang.nativeName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    when {
                        downloading -> CircularProgressWithPercent(pct = pct, circleSize = 20.dp)
                        downloaded -> IconButton(onClick = { onDeleteLang(lang.code) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove ${lang.name} pack",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        else -> IconButton(onClick = { onDownloadLang(lang.code) }) {
                            Icon(
                                Icons.Rounded.Download,
                                contentDescription = "Download ${lang.name} pack",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
