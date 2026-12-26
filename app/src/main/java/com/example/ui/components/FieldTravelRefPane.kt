package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.CountryEmergencyCatalog
import com.example.core.FxRatesState
import com.example.core.TravelCurrencyCatalog
import com.example.core.WorldClockCatalog
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun TravelRefPane(
    fxRatesState: FxRatesState,
    isRefreshingFx: Boolean,
    worldClockZones: List<String>,
    onRefreshFx: () -> Unit,
    onUpdateWorldClocks: (List<String>) -> Unit
) {
    var activeSubTab by remember { mutableIntStateOf(0) } // 0 = Currency FX, 1 = Plugs & Travel Spec, 2 = World Clock
    var amountText by remember { mutableStateOf("100") }
    var fromCurrency by remember { mutableStateOf("USD") }
    var toCurrency by remember { mutableStateOf("IDR") }
    var plugQuery by remember { mutableStateOf("") }
    var showAddClockDialog by remember { mutableStateOf(false) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(activeSubTab) {
        if (activeSubTab == 2) {
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(15_000L)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("travel_ref_pane"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = activeSubTab == 0,
                    onClick = { activeSubTab = 0 },
                    leadingIcon = { Icon(Icons.Rounded.CurrencyExchange, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Currency") },
                    modifier = Modifier.weight(1f).testTag("tab_travel_fx")
                )
                FilterChip(
                    selected = activeSubTab == 1,
                    onClick = { activeSubTab = 1 },
                    leadingIcon = { Icon(Icons.Rounded.ElectricalServices, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Plugs") },
                    modifier = Modifier.weight(1f).testTag("tab_travel_plugs")
                )
                FilterChip(
                    selected = activeSubTab == 2,
                    onClick = { activeSubTab = 2 },
                    leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Clocks") },
                    modifier = Modifier.weight(1f).testTag("tab_travel_clocks")
                )
            }
        }

        when (activeSubTab) {
            0 -> {
                item {
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    val converted = TravelCurrencyCatalog.convert(amount, fromCurrency, toCurrency, fxRatesState.ratesVsUsd)
                    val unitRate = TravelCurrencyCatalog.convert(1.0, fromCurrency, toCurrency, fxRatesState.ratesVsUsd)
                    val updatedStr = remember(fxRatesState.updatedAtMs) {
                        if (fxRatesState.updatedAtMs <= 0L) "Built-in baseline rates"
                        else "Cached ${SimpleDateFormat("MMM dd HH:mm", Locale.US).format(Date(fxRatesState.updatedAtMs))}"
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Offline Currency Converter",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = updatedStr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (fxRatesState.isLiveFetched) NomadTheme.colors.ok else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = onRefreshFx,
                                    enabled = !isRefreshingFx,
                                    modifier = Modifier.testTag("refresh_fx_rates_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text(if (isRefreshingFx) "Syncing…" else "Sync")
                                }
                            }

                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { amountText = it },
                                label = { Text("Amount ($fromCurrency)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("fx_amount_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CurrencyPickerButton(
                                    code = fromCurrency,
                                    onSelect = { fromCurrency = it },
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        val tmp = fromCurrency
                                        fromCurrency = toCurrency
                                        toCurrency = tmp
                                    },
                                    modifier = Modifier.testTag("fx_swap_button")
                                ) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap currencies")
                                }
                                CurrencyPickerButton(
                                    code = toCurrency,
                                    onSelect = { toCurrency = it },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = formatCurrencyAmount(converted, toCurrency),
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "1 $fromCurrency = ${formatCurrencyAmount(unitRate, toCurrency)}",
                                        fontFamily = MonoFontFamily,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    OutlinedTextField(
                        value = plugQuery,
                        onValueChange = { plugQuery = it },
                        label = { Text("Search country, plug type (e.g. G, C, F) or voltage") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("plug_guide_search_input")
                    )
                }

                val q = plugQuery.trim().lowercase()
                val filtered = CountryEmergencyCatalog.ALL.filter {
                    q.isEmpty() || it.country.lowercase().contains(q) ||
                        it.plugTypes.lowercase().contains(q) ||
                        it.voltage.lowercase().contains(q)
                }

                items(filtered, key = { "plug_${it.iso2}" }) { entry ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.country,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Dial ${entry.dialingCode} · Drive ${entry.driveSide}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Plug ${entry.plugTypes}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = entry.voltage,
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Multi-Zone Expedition Clock",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        OutlinedButton(
                            onClick = { showAddClockDialog = true },
                            modifier = Modifier.testTag("add_world_clock_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Add Zone")
                        }
                    }
                }

                items(worldClockZones, key = { it }) { zoneId ->
                    val tz = remember(zoneId) { TimeZone.getTimeZone(zoneId) }
                    val cityLabel = remember(zoneId) {
                        WorldClockCatalog.ALL.firstOrNull { it.zoneId == zoneId }?.city
                            ?: zoneId.substringAfterLast('/').replace('_', ' ')
                    }
                    val timeFmt = remember(tz) {
                        SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = tz }
                    }
                    val dateFmt = remember(tz) {
                        SimpleDateFormat("EEE, MMM dd", Locale.US).apply { timeZone = tz }
                    }
                    val offsetLabel = remember(tz, nowMs) {
                        WorldClockCatalog.formatOffset(tz.getOffset(nowMs))
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cityLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${dateFmt.format(Date(nowMs))} · $offsetLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = timeFmt.format(Date(nowMs)),
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (worldClockZones.size > 1) {
                                    IconButton(onClick = { onUpdateWorldClocks(worldClockZones - zoneId) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove timezone $cityLabel"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddClockDialog) {
        val available = WorldClockCatalog.ALL.filter { it.zoneId !in worldClockZones }
        AlertDialog(
            onDismissRequest = { showAddClockDialog = false },
            title = { Text("Add Time Zone") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(available, key = { it.zoneId }) { city ->
                        OutlinedButton(
                            onClick = {
                                onUpdateWorldClocks(worldClockZones + city.zoneId)
                                showAddClockDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("${city.city} (${city.region})")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddClockDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun CurrencyPickerButton(
    code: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = code,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            TravelCurrencyCatalog.CURRENCY_NAMES.forEach { (c, name) ->
                DropdownMenuItem(
                    text = { Text("$c — $name") },
                    onClick = {
                        onSelect(c)
                        expanded = false
                    }
                )
            }
        }
    }
}

private fun formatCurrencyAmount(value: Double, code: String): String {
    val zeroDecimal = code in setOf("JPY", "IDR", "VND", "KRW")
    return if (zeroDecimal) {
        String.format(Locale.US, "%,.0f %s", value, code)
    } else {
        String.format(Locale.US, "%,.2f %s", value, code)
    }
}
