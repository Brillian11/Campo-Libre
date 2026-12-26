package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.EmergencyCommsHelper
import com.example.core.GpsFix
import com.example.core.IceMedicalProfile
import com.example.core.QrCodeCanvas
import com.example.core.SosAudioEngine
import com.example.core.WhistlePattern
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NomadTheme
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun EmergencyHubPane(
    iceProfile: IceMedicalProfile,
    safetyTimerTargetMs: Long,
    safetyTimerLabel: String,
    gpsFix: GpsFix?,
    gpsLocation: Pair<Double, Double>?,
    onSaveIce: (IceMedicalProfile) -> Unit,
    onStartTimer: (minutes: Int, label: String, contact: String) -> Unit,
    onClearTimer: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var activePattern by remember { mutableStateOf(WhistlePattern.OFF) }
    var showEditIceDialog by remember { mutableStateOf(false) }
    var showResponderView by remember { mutableStateOf(false) }
    var showIceQrDialog by remember { mutableStateOf(false) }
    var customTimerNote by remember { mutableStateOf(safetyTimerLabel.ifBlank { "Trail / Field check-in" }) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(safetyTimerTargetMs) {
        if (safetyTimerTargetMs > 0L) {
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { SosAudioEngine.stop() }
    }

    fun toggleWhistle(pattern: WhistlePattern) {
        val next = if (activePattern == pattern) WhistlePattern.OFF else pattern
        activePattern = next
        if (next == WhistlePattern.OFF) SosAudioEngine.stop() else SosAudioEngine.start(scope, next)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("emergency_hub_pane"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Acoustic SOS Whistle & Rescue Siren
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (activePattern != WhistlePattern.OFF) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Column {
                                Text(
                                    text = "Acoustic Rescue Whistle",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Dual-tone 3.15 kHz pea-whistle & rescue siren",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (activePattern != WhistlePattern.OFF) {
                            Surface(
                                color = MaterialTheme.colorScheme.error,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onError,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WhistlePatternButton(
                            label = "SOS Whistle",
                            active = activePattern == WhistlePattern.SOS_WHISTLE,
                            tag = "whistle_sos_button",
                            onClick = { toggleWhistle(WhistlePattern.SOS_WHISTLE) },
                            modifier = Modifier.weight(1f)
                        )
                        WhistlePatternButton(
                            label = "Steady",
                            active = activePattern == WhistlePattern.CONTINUOUS_WHISTLE,
                            tag = "whistle_steady_button",
                            onClick = { toggleWhistle(WhistlePattern.CONTINUOUS_WHISTLE) },
                            modifier = Modifier.weight(1f)
                        )
                        WhistlePatternButton(
                            label = "Siren",
                            active = activePattern == WhistlePattern.RESCUE_SIREN,
                            tag = "whistle_siren_button",
                            onClick = { toggleWhistle(WhistlePattern.RESCUE_SIREN) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (activePattern != WhistlePattern.OFF) {
                        Button(
                            onClick = {
                                activePattern = WhistlePattern.OFF
                                SosAudioEngine.stop()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("whistle_stop_button")
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text("Stop Acoustic Signal")
                        }
                    }
                }
            }
        }

        // 2. Zero-Data SMS Check-In & SOS Coordinates
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "SMS Check-In & Position Beacon",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Works with cellular voice/SMS even when mobile data is down. Pre-fills GPS, MGRS, altitude & battery%.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val targetRecipient = iceProfile.primaryContactPhone.ifBlank { iceProfile.secondaryContactPhone }
                    if (targetRecipient.isNotBlank()) {
                        Text(
                            text = "Recipient: ${iceProfile.primaryContactName.ifBlank { "ICE Contact" }} ($targetRecipient)",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = MonoFontFamily,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val msg = EmergencyCommsHelper.buildCheckInMessage(
                                    context = context,
                                    isDistress = false,
                                    gpsFix = gpsFix,
                                    fallbackLatLon = gpsLocation,
                                    profile = iceProfile
                                )
                                val ok = EmergencyCommsHelper.launchSmsComposer(context, targetRecipient, msg)
                                if (!ok) onNotify("No SMS app available on this device")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NomadTheme.colors.ok),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sms_checkin_ok_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("I AM OK")
                        }
                        Button(
                            onClick = {
                                val msg = EmergencyCommsHelper.buildCheckInMessage(
                                    context = context,
                                    isDistress = true,
                                    gpsFix = gpsFix,
                                    fallbackLatLon = gpsLocation,
                                    profile = iceProfile
                                )
                                val ok = EmergencyCommsHelper.launchSmsComposer(context, targetRecipient, msg)
                                if (!ok) onNotify("No SMS app available on this device")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sms_sos_distress_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("SOS SMS")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val msg = EmergencyCommsHelper.buildCheckInMessage(
                                context = context,
                                isDistress = false,
                                gpsFix = gpsFix,
                                fallbackLatLon = gpsLocation,
                                profile = iceProfile
                            )
                            clipboard.setText(AnnotatedString(msg))
                            onNotify("Copied check-in coordinates & battery report")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("copy_checkin_text_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Copy Position Summary")
                    }
                }
            }
        }

        // 3. Safety Check-In Timer
        item {
            val remainingSec = ((safetyTimerTargetMs - nowMs) / 1000L)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (safetyTimerTargetMs > 0L && remainingSec <= 0L) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = NomadTheme.colors.warn
                        )
                        Text(
                            text = "Safety Check-In Countdown",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    if (safetyTimerTargetMs > 0L) {
                        val absSec = kotlin.math.abs(remainingSec)
                        val hh = absSec / 3600
                        val mm = (absSec % 3600) / 60
                        val ss = absSec % 60
                        val clock = String.format(Locale.US, "%02d:%02d:%02d", hh, mm, ss)
                        Surface(
                            color = if (remainingSec <= 0L) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (remainingSec <= 0L) "OVERDUE +$clock" else "DUE IN $clock",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (remainingSec <= 0L) MaterialTheme.colorScheme.onErrorContainer else NomadTheme.colors.warn
                                )
                                Text(
                                    text = safetyTimerLabel.ifBlank { "Safety check-in" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (remainingSec <= 0L) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onClearTimer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("clear_safety_timer_button")
                        ) {
                            Text("Confirm Safe / Cancel Timer")
                        }
                    } else {
                        OutlinedTextField(
                            value = customTimerNote,
                            onValueChange = { customTimerNote = it },
                            label = { Text("Task / route note") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("safety_timer_label_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(15 to "15m", 30 to "30m", 60 to "1h", 240 to "4h").forEach { (mins, label) ->
                                OutlinedButton(
                                    onClick = {
                                        onStartTimer(mins, customTimerNote, iceProfile.primaryContactPhone)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("safety_timer_${mins}m_button")
                                ) {
                                    Text(label)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Offline ICE Medical Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MedicalServices,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "In Case of Emergency (ICE)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        IconButton(
                            onClick = { showEditIceDialog = true },
                            modifier = Modifier.testTag("edit_ice_profile_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit ICE Medical Card")
                        }
                    }

                    if (!iceProfile.isConfigured()) {
                        Text(
                            text = "No medical or emergency contact saved yet. Tap Edit to configure blood type, allergies, medications & ICE phone numbers offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        if (iceProfile.fullName.isNotBlank()) {
                            Text(
                                text = iceProfile.fullName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IceBadge("BLOOD", iceProfile.bloodType)
                            if (iceProfile.organDonor) IceBadge("DONOR", "YES")
                        }
                        if (iceProfile.allergies.isNotBlank()) {
                            IceDetailRow("Allergies", iceProfile.allergies)
                        }
                        if (iceProfile.medicalConditions.isNotBlank()) {
                            IceDetailRow("Conditions", iceProfile.medicalConditions)
                        }
                        if (iceProfile.medications.isNotBlank()) {
                            IceDetailRow("Medications", iceProfile.medications)
                        }
                        if (iceProfile.primaryContactPhone.isNotBlank()) {
                            IceDetailRow(
                                "ICE 1 (${iceProfile.primaryContactName.ifBlank { "Primary" }})",
                                iceProfile.primaryContactPhone
                            )
                        }
                        if (iceProfile.secondaryContactPhone.isNotBlank()) {
                            IceDetailRow(
                                "ICE 2 (${iceProfile.secondaryContactName.ifBlank { "Backup" }})",
                                iceProfile.secondaryContactPhone
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showResponderView = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_responder_ice_button")
                        ) {
                            Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Responder View")
                        }
                        OutlinedButton(
                            onClick = { showIceQrDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("show_ice_qr_button")
                        ) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("ICE QR")
                        }
                    }
                }
            }
        }
    }

    if (showEditIceDialog) {
        EditIceProfileDialog(
            initial = iceProfile,
            onSave = {
                onSaveIce(it)
                showEditIceDialog = false
            },
            onDismiss = { showEditIceDialog = false }
        )
    }

    if (showResponderView) {
        ResponderFullscreenDialog(
            profile = iceProfile,
            onDismiss = { showResponderView = false }
        )
    }

    if (showIceQrDialog) {
        val summary = iceProfile.toQrSummary().take(102)
        AlertDialog(
            onDismissRequest = { showIceQrDialog = false },
            title = { Text("Emergency ICE QR Card") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QrCodeCanvas(content = summary, size = 190.dp)
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = MonoFontFamily
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showIceQrDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun WhistlePatternButton(
    label: String,
    active: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(12.dp),
        color = if (active) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = label,
                tint = if (active) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (active) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun IceBadge(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.errorContainer
    ) {
        Text(
            text = "$label: $value",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun IceDetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun EditIceProfileDialog(
    initial: IceMedicalProfile,
    onSave: (IceMedicalProfile) -> Unit,
    onDismiss: () -> Unit
) {
    var fullName by remember { mutableStateOf(initial.fullName) }
    var bloodType by remember { mutableStateOf(initial.bloodType) }
    var allergies by remember { mutableStateOf(initial.allergies) }
    var conditions by remember { mutableStateOf(initial.medicalConditions) }
    var meds by remember { mutableStateOf(initial.medications) }
    var p1Name by remember { mutableStateOf(initial.primaryContactName) }
    var p1Phone by remember { mutableStateOf(initial.primaryContactPhone) }
    var p2Name by remember { mutableStateOf(initial.secondaryContactName) }
    var p2Phone by remember { mutableStateOf(initial.secondaryContactPhone) }
    var notes by remember { mutableStateOf(initial.emergencyNotes) }
    var donor by remember { mutableStateOf(initial.organDonor) }

    val bloodOptions = listOf("Unknown", "O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ICE Medical Card") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Blood Type", style = MaterialTheme.typography.labelSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bloodOptions.take(5).forEach { bt ->
                        FilterChip(
                            selected = bloodType == bt,
                            onClick = { bloodType = bt },
                            label = { Text(bt) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bloodOptions.drop(5).forEach { bt ->
                        FilterChip(
                            selected = bloodType == bt,
                            onClick = { bloodType = bt },
                            label = { Text(bt) }
                        )
                    }
                }
                OutlinedTextField(
                    value = allergies,
                    onValueChange = { allergies = it },
                    label = { Text("Allergies (e.g. Penicillin, Bee sting)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = conditions,
                    onValueChange = { conditions = it },
                    label = { Text("Medical Conditions") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = meds,
                    onValueChange = { meds = it },
                    label = { Text("Daily Medications") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = p1Name,
                    onValueChange = { p1Name = it },
                    label = { Text("ICE Contact 1 Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = p1Phone,
                    onValueChange = { p1Phone = it },
                    label = { Text("ICE Contact 1 Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = p2Name,
                    onValueChange = { p2Name = it },
                    label = { Text("ICE Contact 2 Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = p2Phone,
                    onValueChange = { p2Phone = it },
                    label = { Text("ICE Contact 2 Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Emergency Notes / Insurance ID") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { donor = !donor }
                ) {
                    Checkbox(checked = donor, onCheckedChange = { donor = it })
                    Text("Registered Organ Donor")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    IceMedicalProfile(
                        fullName = fullName.trim(),
                        bloodType = bloodType,
                        allergies = allergies.trim(),
                        medicalConditions = conditions.trim(),
                        medications = meds.trim(),
                        primaryContactName = p1Name.trim(),
                        primaryContactPhone = p1Phone.trim(),
                        secondaryContactName = p2Name.trim(),
                        secondaryContactPhone = p2Phone.trim(),
                        emergencyNotes = notes.trim(),
                        organDonor = donor
                    )
                )
            }) { Text("Save Offline") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ResponderFullscreenDialog(
    profile: IceMedicalProfile,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = Color(0xFF140707),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = Color(0xFFFF6B6B))
                        Text(
                            text = "FIRST RESPONDER MEDICAL INFO",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFFFF6B6B)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close responder card", tint = Color.White)
                    }
                }
                HorizontalDivider(color = Color(0xFF5C1D1D))
                Text(
                    text = profile.fullName.ifBlank { "Patient Name Not Set" },
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF8B1A1A)
                ) {
                    Text(
                        text = "BLOOD GROUP: ${profile.bloodType}  ${if (profile.organDonor) "· ORGAN DONOR" else ""}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
                if (profile.allergies.isNotBlank()) {
                    ResponderField("CRITICAL ALLERGIES", profile.allergies, highlight = true)
                }
                if (profile.medicalConditions.isNotBlank()) {
                    ResponderField("CONDITIONS", profile.medicalConditions)
                }
                if (profile.medications.isNotBlank()) {
                    ResponderField("MEDICATIONS", profile.medications)
                }
                if (profile.emergencyNotes.isNotBlank()) {
                    ResponderField("NOTES / INSURANCE", profile.emergencyNotes)
                }
                if (profile.primaryContactPhone.isNotBlank()) {
                    Button(
                        onClick = { EmergencyCommsHelper.launchDialer(context, profile.primaryContactPhone) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("CALL ICE 1: ${profile.primaryContactName.ifBlank { profile.primaryContactPhone }}")
                    }
                }
                if (profile.secondaryContactPhone.isNotBlank()) {
                    OutlinedButton(
                        onClick = { EmergencyCommsHelper.launchDialer(context, profile.secondaryContactPhone) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            "CALL ICE 2: ${profile.secondaryContactName.ifBlank { profile.secondaryContactPhone }}",
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResponderField(label: String, value: String, highlight: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (highlight) Color(0xFFFFB4AB) else Color(0xFFD1D5DB)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )
    }
}
