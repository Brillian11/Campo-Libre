package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme

private data class AboutFeature(
    val icon: ImageVector,
    val title: String,
    val description: String
)

private data class OpenSourceCredit(
    val name: String,
    val role: String,
    val license: String
)

private val AppFeatures = listOf(
    AboutFeature(
        icon = Icons.Rounded.MenuBook,
        title = "Offline Library, PDF & Unified ZIM Readers",
        description = "Read PDFs with real thumbnail previews, white-paper lock, zoom, and auto-hiding fullscreen chrome; explore EPUB chapters, multi-language field guides, and OpenZIM archives with a unified dropdown tool menu."
    ),
    AboutFeature(
        icon = Icons.Rounded.AutoAwesome,
        title = "Dual-Model Offline AI & Semantic Search (RAG)",
        description = "Pair any local GGUF chatbot LLM or clean offline Search engine with a separate GGUF embedding model for dense vector RAG across your Library—plus single-tap Listen/Pause playback and clickable sources."
    ),
    AboutFeature(
        icon = Icons.Rounded.Translate,
        title = "Offline Translator & Word Dictionary",
        description = "Translate full sentences across 50+ languages offline with automatic regional language-pack downloads, progress tracking, and per-word offline dictionary lookups in one unified screen."
    ),
    AboutFeature(
        icon = Icons.Rounded.Language,
        title = "Multi-Language UI & System Language Sync",
        description = "Switch the entire app interface between system language and localized translations including English, Indonesian, Spanish, Arabic (RTL), French, German, Japanese, and Chinese."
    ),
    AboutFeature(
        icon = Icons.Rounded.Build,
        title = "Field Toolkit & AI Model Guide",
        description = "Use offline compass, barometer, inclinometer, solar/lunar horizon tracker, Morse beacon, unit & survival calculators, plus a built-in AI Model Selection Guide and multi-thread CPU benchmark."
    ),
    AboutFeature(
        icon = Icons.Rounded.Science,
        title = "Open-Access Store & Dedicated Embedders",
        description = "Browse Play Store–style detail pages for OpenZIM packs, Chatbot GGUFs, dedicated Semantic Embedding models, and open-access research PDFs with cached catalogs and background sync."
    ),
    AboutFeature(
        icon = Icons.Rounded.WifiTethering,
        title = "Campo Libre Server (LAN Web UI)",
        description = "Host your Library, white-paper PDF viewer, rich Field Guides, and OpenZIM archives over local Wi-Fi with password protection so any browser or nearby Campo Libre device can read and download offline."
    ),
    AboutFeature(
        icon = Icons.Rounded.Map,
        title = "Offline Maps, Weather & Navigation",
        description = "Download vector and topographic map areas, inspect global weather & radar timelines, record GPS breadcrumb tracks, drop pins with photos, and export/import GPX/JSON."
    ),
    AboutFeature(
        icon = Icons.Rounded.SportsEsports,
        title = "20 Built-In Offline Field Games",
        description = "Play 20 offline strategy, puzzle, board, and arcade games with persistent saved progress and best scores."
    ),
    AboutFeature(
        icon = Icons.Rounded.Memory,
        title = "RAM-Safe Engine Governor & Storage",
        description = "Enforces live RAM budgets, Eco/Balanced/Fast/Max Mode profiles, capability cautions for small models, and zero-permission Storage Access Framework SD-card mirroring."
    )
)

private val ResearchAndCatalogRepositories = listOf(
    OpenSourceCredit("OpenAlex", "Scholarly metadata graph & open-access PDF endpoints", "CC0 / Publisher OA"),
    OpenSourceCredit("arXiv", "Physics, CS, math & quantitative preprints with direct PDFs", "arXiv Open"),
    OpenSourceCredit("Europe PMC & PubMed Central", "Biomedical & life-science peer-reviewed open access", "PMC Open Access"),
    OpenSourceCredit("bioRxiv & medRxiv", "Life-science & health preprints via Europe PMC feed", "Preprint OA"),
    OpenSourceCredit("Semantic Scholar", "Academic paper graph & open-access PDF discovery", "Public Graph API"),
    OpenSourceCredit("DOAJ", "Curated directory of legitimate open-access journals", "DOAJ OA"),
    OpenSourceCredit("Zenodo", "CERN open research repository with direct PDF downloads", "Open Licenses"),
    OpenSourceCredit("HAL Open Archive", "French & European academic open repository", "HAL Open"),
    OpenSourceCredit("Internet Archive", "Public-domain books, field manuals & downloadable texts", "Public Domain / OA"),
    OpenSourceCredit("OpenLibrary", "Open book catalog metadata, cover previews & public texts", "Public Domain"),
    OpenSourceCredit("Unpaywall", "Legal DOI-to-open-access green/gold PDF resolver", "Unpaywall v2"),
    OpenSourceCredit("Wikipedia & Wikimedia Commons", "Multi-language article search, summaries & place geosearch media", "CC BY-SA 4.0"),
    OpenSourceCredit("Kiwix & library.kiwix.org", "Compressed offline OpenZIM knowledge catalogs & archives", "GPL-3.0"),
    OpenSourceCredit("Learning Equality Kolibri Studio", "Open educational channel metadata & curriculum archive compatibility", "MIT"),
    OpenSourceCredit("Hugging Face Hub", "Open-weight quantized GGUF chatbot & embedding discovery", "Apache-2.0"),
    OpenSourceCredit("Open-Meteo (ECMWF, GFS, DWD ICON & AQI)", "Global multi-model weather forecasts, marine & US AQI grids", "CC BY 4.0"),
    OpenSourceCredit("RainViewer", "Live & nowcast global precipitation radar tile feeds", "Public Feed"),
    OpenSourceCredit("NASA EONET & Earthdata GIBS", "Open wildfire/storm hazard telemetry & VIIRS night imagery tiles", "NASA Open Data"),
    OpenSourceCredit("GDACS & NOAA / National Weather Service", "Tropical cyclone advisories & active severe weather alerts", "Public Domain / Open"),
    OpenSourceCredit("Overpass API, Nominatim & Photon (Komoot)", "OSM POI search, administrative boundary geometry & geocoding", "ODbL / Apache-2.0"),
    OpenSourceCredit("OpenFreeMap, OpenTopoMap, CyclOSM & OpenSeaMap", "Vector, topographic, cycling & nautical map styles", "ODbL / CC BY-SA"),
    OpenSourceCredit("Esri World Imagery, Ocean & Reference Layers", "Satellite imagery, ocean basemap & transparent reference labels", "ArcGIS Online"),
    OpenSourceCredit("Mapzen Terrarium Elevation Tiles (AWS)", "Global terrain elevation DEM tiles for 3D relief shading", "Public / AWS Open"),
    OpenSourceCredit("Waze Live Map", "Live community traffic congestion & road incident feeds", "Public Live Feed"),
    OpenSourceCredit("Open Exchange Rates & GeoIP (ipwho.is / ipapi.co / country.is)", "Offline-cached currency conversion & regional pack detection", "Open APIs")
)

private val OpenSourceCredits = listOf(
    OpenSourceCredit("Project NOMAD (Crosstalk Solutions)", "Open-source offline knowledge & field-server architecture inspiring Campo Libre", "Apache-2.0"),
    OpenSourceCredit("llama.cpp / llama-android", "On-device GGUF chat inference & dense text vector embeddings", "MIT"),
    OpenSourceCredit("Open-Weight Quantized Models", "Qwen, SmolLM2, Gemma, Llama, EmbeddingGemma, MiniLM, Nomic & BGE", "Apache / Gemma / Llama"),
    OpenSourceCredit("Google ML Kit Translate", "On-device neural machine translation across 50+ offline packs", "Google APIs ToS"),
    OpenSourceCredit("OpenZIM Spec & SQLite FTS4", "ZIM binary container reader, LZMA/Zstd chunks & full-text index", "GPL-3.0 / Public Domain"),
    OpenSourceCredit("MapLibre Native Android", "Offline vector, street, satellite & topo map rendering", "BSD-2-Clause"),
    OpenSourceCredit("Valhalla & OSRM", "Turn-by-turn road, bike & trail routing", "MIT / BSD-2-Clause"),
    OpenSourceCredit("Zstandard (zstd-jni) & XZ", "Fast streaming archive and ZIM cluster decompression", "BSD / Public Domain"),
    OpenSourceCredit("Jetpack Compose & Material 3", "Adaptive UI framework, dynamic theming & layouts", "Apache-2.0"),
    OpenSourceCredit("AndroidX Room, DataStore & Car App", "Offline SQLite documents, dense vectors, tracks & Android Auto", "Apache-2.0"),
    OpenSourceCredit("Android WebView, PdfRenderer & SAF", "Sandboxed article rendering, native PDF tiles & SD storage", "Apache-2.0"),
    OpenSourceCredit("Android TextToSpeech & Sensors", "Offline voice playback, compass, barometer & tilt telemetry", "Android SDK"),
    OpenSourceCredit("Android JobScheduler & NsdManager", "Daily background catalog checks & Wi-Fi mDNS peer discovery", "Android SDK"),
    OpenSourceCredit("Coil, OkHttp, Retrofit & Moshi", "Image loading, resumable HTTP downloads & JSON serialization", "Apache-2.0")
)

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("about_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("about_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "About Campo Libre",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Hero card
                item {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_nomad_icon_1797788884076),
                                contentDescription = "Campo Libre app icon",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Campo Libre",
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Version 1.0 · Inspired by Project NOMAD",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Built to keep maps, weather overlays, books, encyclopedias, AI answers, LAN sharing, and field tools working when the grid goes down.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Features section header
                item {
                    Text(
                        text = "FEATURES",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .padding(start = 4.dp, top = 4.dp)
                    )
                }

                items(AppFeatures) { feature ->
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = feature.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = feature.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = feature.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Content sources & repositories header
                item {
                    Text(
                        text = "CONTENT SOURCES & REPOSITORIES",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .padding(start = 4.dp, top = 8.dp)
                    )
                }

                item {
                    CreditListCard(
                        credits = ResearchAndCatalogRepositories,
                        footerNote = "CORE (API key required) and BASE (institutional IP gating) are noted without direct bundling; shadow libraries and paywall/DRM circumvention (such as Anna's Archive and Sci-Hub) are strictly excluded."
                    )
                }

                // Open-source projects header
                item {
                    Text(
                        text = "PROJECTS & OPEN-SOURCE STACK",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .padding(start = 4.dp, top = 8.dp)
                    )
                }

                item {
                    CreditListCard(credits = OpenSourceCredits)
                }

                // Privacy posture
                item {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "PRIVACY & LOCAL DATA",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = NomadTheme.colors.ok
                            )
                            Text(
                                text = "Imported PDF/EPUB books, GPS tracks, waypoints, offline packs, and AI conversations stay on your device with no account required. Internet is only used for user downloads, place searches, and optional daily catalog refreshes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreditListCard(
    credits: List<OpenSourceCredit>,
    footerNote: String? = null
) {
    Surface(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            credits.forEachIndexed { idx, credit ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = credit.name,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = credit.role,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = credit.license,
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = NomadTheme.colors.ok,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                if (idx < credits.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }
            }
            if (!footerNote.isNullOrBlank()) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
                Text(
                    text = footerNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}
