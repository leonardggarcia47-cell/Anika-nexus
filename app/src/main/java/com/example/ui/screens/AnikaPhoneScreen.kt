package com.example.ui.screens

import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PhoneDispatchLogEntity
import com.example.domain.AnikaConstants
import com.example.domain.AnikaExtension
import com.example.domain.PhoneDirectory
import com.example.ui.AnikaUiState
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.TerminalCard
import com.example.ui.components.formatTimestamp

@Composable
fun AnikaPhoneScreen(
    uiState: AnikaUiState,
    onNavigateBack: () -> Unit,
    onSelectExtension: (AnikaExtension) -> Unit,
    onDialedNumberChanged: (String) -> Unit,
    onAppendDigit: (String) -> Unit,
    onBackspaceDigit: () -> Unit,
    onClearNumber: () -> Unit,
    onInquiryChanged: (String) -> Unit,
    onRouteInquiryWithGemini: () -> Unit,
    onRecordIntentAction: (String, String) -> Unit,
    onClearLogs: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val phoneState = uiState.chain.phone

    val toneGenerator = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_DTMF, 65) }.getOrNull()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { toneGenerator?.release() }
        }
    }

    fun playDtmf(digit: String) {
        val tone = when (digit) {
            "0" -> ToneGenerator.TONE_DTMF_0
            "1" -> ToneGenerator.TONE_DTMF_1
            "2" -> ToneGenerator.TONE_DTMF_2
            "3" -> ToneGenerator.TONE_DTMF_3
            "4" -> ToneGenerator.TONE_DTMF_4
            "5" -> ToneGenerator.TONE_DTMF_5
            "6" -> ToneGenerator.TONE_DTMF_6
            "7" -> ToneGenerator.TONE_DTMF_7
            "8" -> ToneGenerator.TONE_DTMF_8
            "9" -> ToneGenerator.TONE_DTMF_9
            "*" -> ToneGenerator.TONE_DTMF_S
            "#" -> ToneGenerator.TONE_DTMF_P
            else -> null
        }
        if (tone != null) {
            runCatching { toneGenerator?.startTone(tone, 110) }
        }
    }

    fun launchDialIntent(phoneNumber: String, note: String = "") {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) return
        onRecordIntentAction("DIAL_INTENT", note)
        runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned"))
            context.startActivity(intent)
        }
    }

    fun launchSmsIntent(phoneNumber: String, messageBody: String) {
        val cleaned = phoneNumber.trim()
        if (cleaned.isEmpty()) return
        onRecordIntentAction("SMS_INTENT", messageBody.take(120))
        runCatching {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleaned")).apply {
                if (messageBody.isNotBlank()) {
                    putExtra("sms_body", messageBody)
                }
            }
            context.startActivity(intent)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Switchboard Hero Header Card
        item {
            TerminalCard(highlightBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("phone_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.phone_back_cd),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.phone_system_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${AnikaConstants.ORG_NAME} · ${AnikaConstants.ORG_LOCATION}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    StatusPill(label = "PBX ONLINE", tone = StatusTone.VOLT)
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricTile(
                        label = "ACTIVE DESK",
                        value = "Ext. ${phoneState.selectedExtension.extNumber}",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "EXTENSIONS",
                        value = "${PhoneDirectory.extensions.size} Lines",
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "DISPATCHES",
                        value = "${uiState.phoneLogs.size}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Tactile DTMF Dialer & Zero-Permission Dispatch Card
        item {
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.PhoneInTalk,
                        contentDescription = stringResource(R.string.phone_dialer_title),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.phone_dialer_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Routing via system dialer & messenger (ACTION_DIAL / ACTION_SENDTO) — zero call-log or SMS interception permissions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = phoneState.dialedNumber,
                    onValueChange = onDialedNumberChanged,
                    label = { Text("Target Phone Number or Extension") },
                    singleLine = true,
                    trailingIcon = {
                        Row {
                            IconButton(
                                onClick = onBackspaceDigit,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("phone_backspace_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = "Backspace digit"
                                )
                            }
                            IconButton(
                                onClick = onClearNumber,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("phone_clear_number_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = "Clear number"
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("phone_number_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                val dialRows = listOf(
                    listOf("1" to "", "2" to "ABC", "3" to "DEF"),
                    listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
                    listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
                    listOf("*" to "", "0" to "+", "#" to "")
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    dialRows.forEach { rowDigits ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowDigits.forEach { (digit, subLabel) ->
                                OutlinedButton(
                                    onClick = {
                                        playDtmf(digit)
                                        onAppendDigit(digit)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 54.dp)
                                        .testTag("dial_pad_key_$digit")
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = digit,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (subLabel.isNotEmpty()) {
                                            Text(
                                                text = subLabel,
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

                Spacer(modifier = Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            launchDialIntent(
                                phoneState.dialedNumber,
                                "Direct switchboard dial (${phoneState.selectedExtension.department})"
                            )
                        },
                        enabled = phoneState.dialedNumber.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                            .testTag("phone_dial_intent_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "Place call in system dialer",
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text("DIAL LINE")
                    }

                    OutlinedButton(
                        onClick = {
                            val defaultMsg = phoneState.routingResult?.followUpSmsBody
                                ?: "Anika Inc · Garcia Holdings LLC Switchboard dispatch for ${phoneState.selectedExtension.department} (Ext. ${phoneState.selectedExtension.extNumber})."
                            launchSmsIntent(phoneState.dialedNumber, defaultMsg)
                        },
                        enabled = phoneState.dialedNumber.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                            .testTag("phone_sms_intent_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Message,
                            contentDescription = "Open SMS dispatch",
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text("SMS DISPATCH")
                    }
                }
            }
        }

        // Gemini AI Virtual Receptionist & Auto-Attendant Card
        item {
            TerminalCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.SupportAgent,
                        contentDescription = stringResource(R.string.phone_ai_receptionist_title),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.phone_ai_receptionist_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Powered by Firebase AI Logic (gemini-3.8-flash). Screen incoming caller inquiries, match the right Anika extension, and draft an executive greeting & SMS script.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = phoneState.inquiryInput,
                    onValueChange = onInquiryChanged,
                    label = { Text("Caller Inquiry / Voicemail Note") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("phone_ai_inquiry_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = onRouteInquiryWithGemini,
                    enabled = !phoneState.isRoutingCall && phoneState.inquiryInput.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("phone_ai_route_button")
                ) {
                    if (phoneState.isRoutingCall) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Routing via Gemini 3.8 Flash...")
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Route call via Gemini AI",
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text("ROUTE CALL & DRAFT SCRIPT")
                    }
                }

                phoneState.routingError?.let { errorMsg ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("phone_ai_error_text")
                    )
                }

                phoneState.routingResult?.let { res ->
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("phone_ai_result_card")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Ext. ${res.targetExtension} · ${res.departmentName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                StatusPill(
                                    label = res.priority,
                                    tone = if (res.priority == "URGENT") StatusTone.ERROR else StatusTone.VOLT
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Auto-Attendant Script:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = res.autoAttendantScript,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Draft SMS Follow-Up:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = res.followUpSmsBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    launchSmsIntent(phoneState.dialedNumber, res.followUpSmsBody)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("phone_ai_send_sms_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Message,
                                    contentDescription = "Send drafted SMS",
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                                Text("SEND DRAFTED SMS")
                            }
                        }
                    }
                }
            }
        }

        // Corporate Extension Directory Section
        item {
            SectionHeader(
                title = "Corporate Extension Directory",
                subtitle = "Tap any desk to load into the Anika Switchboard dialer"
            )
        }

        items(PhoneDirectory.extensions, key = { it.extNumber }) { ext ->
            val isSelected = phoneState.selectedExtension.extNumber == ext.extNumber
            TerminalCard(
                highlightBorder = isSelected,
                modifier = Modifier
                    .clickable { onSelectExtension(ext) }
                    .testTag("phone_extension_card_${ext.extNumber}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(
                                label = "EXT ${ext.extNumber}",
                                tone = if (isSelected) StatusTone.VOLT else StatusTone.NEUTRAL
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(label = ext.availability, tone = StatusTone.SUCCESS)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = ext.department,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${ext.leadContact} · ${ext.dialNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = ext.roleSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = {
                            onSelectExtension(ext)
                            launchDialIntent(ext.dialNumber, "Extension ${ext.extNumber}: ${ext.department}")
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("phone_extension_dial_${ext.extNumber}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "Dial Extension ${ext.extNumber}"
                        )
                    }
                }
            }
        }

        // Local Switchboard Dispatch Audit Log
        item {
            SectionHeader(
                title = "Switchboard Dispatch Ledger",
                subtitle = "Persisted locally in Room (${uiState.phoneLogs.size} events)",
                trailing = {
                    OutlinedButton(
                        onClick = onClearLogs,
                        enabled = uiState.phoneLogs.isNotEmpty(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("phone_clear_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Clear dispatch logs",
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text("Clear")
                    }
                }
            )
        }

        if (uiState.phoneLogs.isEmpty()) {
            item {
                TerminalCard {
                    Text(
                        text = "No switchboard dispatches logged yet. Dial an extension or run an AI call triage above.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Start
                    )
                }
            }
        } else {
            items(uiState.phoneLogs, key = { it.id }) { log ->
                PhoneLogCard(log = log)
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun PhoneLogCard(log: PhoneDispatchLogEntity) {
    TerminalCard(modifier = Modifier.testTag("phone_log_card_${log.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                label = log.actionType,
                tone = when (log.actionType) {
                    "AI_ROUTED" -> StatusTone.VOLT
                    "DIAL_INTENT" -> StatusTone.SUCCESS
                    else -> StatusTone.NEUTRAL
                }
            )
            Text(
                text = formatTimestamp(log.timestamp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${log.extensionLabel} (${log.dialedNumber})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (log.notes.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Note: ${log.notes}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        log.aiRoutingSummary?.let { summary ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "AI Script: $summary",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
