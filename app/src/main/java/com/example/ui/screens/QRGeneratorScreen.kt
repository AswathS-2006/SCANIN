package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.data.ClassRoom
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QrCodeImage
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatCountdown
import com.example.ui.theme.Amber100
import com.example.ui.theme.Amber700
import com.example.ui.theme.Crimson100
import com.example.ui.theme.Crimson700
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald700
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.ActiveQrSessionState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QRGeneratorScreen(
    classes: List<ClassRoom>,
    preselectedClassId: String?,
    activeQr: ActiveQrSessionState?,
    records: List<AttendanceRecord>,
    isBusy: Boolean,
    onGenerateQr: (ClassRoom, Int) -> Unit,
    onEndActiveSession: () -> Unit,
    onCopiedNotice: (String) -> Unit,
    onGoToClasses: () -> Unit
) {
    val context = LocalContext.current
    var dropdownExpanded by remember { mutableStateOf(false) }
    var selectedClassId by remember(preselectedClassId, classes) {
        mutableStateOf(
            preselectedClassId?.takeIf { id -> classes.any { it.id == id } }
                ?: classes.firstOrNull()?.id
        )
    }
    val selectedClass = classes.firstOrNull { it.id == selectedClassId }
    val durations = remember { listOf(1, 2, 5, 10, 15) }
    var selectedDuration by remember { mutableIntStateOf(5) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Dynamic QR Generator",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Each session uses a 256-bit random token verified server-side.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (classes.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Rounded.Class,
                title = "Create a class first",
                subtitle = "You need at least one subject before generating a QR attendance session."
            )
            Button(
                onClick = onGoToClasses,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("qr_go_to_classes_button")
            ) {
                Text("Go to Classes")
            }
            return@Column
        }

        // Session setup controls
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedClass?.let { "${it.subjectName} (${it.className})" } ?: "Select a class",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Class & Subject") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                            .testTag("qr_class_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        classes.forEach { item ->
                            DropdownMenuItem(
                                text = { Text("${item.subjectName} · ${item.className}") },
                                onClick = {
                                    selectedClassId = item.id
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Text(
                    text = "Validity Duration",
                    style = MaterialTheme.typography.titleMedium
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    durations.forEach { mins ->
                        FilterChip(
                            selected = selectedDuration == mins,
                            onClick = { selectedDuration = mins },
                            label = { Text("$mins min") },
                            modifier = Modifier.testTag("duration_chip_$mins")
                        )
                    }
                }

                Button(
                    onClick = { selectedClass?.let { onGenerateQr(it, selectedDuration) } },
                    enabled = !isBusy && selectedClass != null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("generate_qr_button")
                ) {
                    Icon(Icons.Rounded.QrCode2, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBusy) "Creating Session..." else "Generate Dynamic QR",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Active QR Display Card
        if (activeQr != null) {
            val scanCount = records.count { it.sessionId == activeQr.session.id }
            val progress = if (activeQr.totalSeconds > 0L) {
                (activeQr.remainingSeconds.toFloat() / activeQr.totalSeconds.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val isEndingSoon = activeQr.isLive && activeQr.remainingSeconds <= 30L

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 2.dp,
                    color = when {
                        !activeQr.isLive -> MaterialTheme.colorScheme.outline
                        isEndingSoon -> Amber700
                        else -> Emerald500
                    }
                ),
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(
                            text = when {
                                activeQr.isEnded -> "SESSION ENDED"
                                activeQr.isExpired -> "EXPIRED"
                                isEndingSoon -> "EXPIRING SOON"
                                else -> "LIVE SESSION"
                            },
                            containerColor = when {
                                !activeQr.isLive -> Crimson100
                                isEndingSoon -> Amber100
                                else -> Emerald100
                            },
                            contentColor = when {
                                !activeQr.isLive -> Crimson700
                                isEndingSoon -> Amber700
                                else -> Emerald700
                            }
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.People,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "$scanCount scanned",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Text(
                        text = activeQr.session.subjectName,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = activeQr.session.className,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Box(contentAlignment = Alignment.Center) {
                        QrCodeImage(
                            content = activeQr.qrJson,
                            dimmed = !activeQr.isLive,
                            modifier = Modifier.size(240.dp)
                        )
                        if (!activeQr.isLive) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = if (activeQr.isEnded) "Session Ended" else "QR Expired",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Crimson700,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = if (isEndingSoon) Amber700 else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formatCountdown(activeQr.remainingSeconds),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMono),
                            color = when {
                                !activeQr.isLive -> Crimson700
                                isEndingSoon -> Amber700
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        color = when {
                            !activeQr.isLive -> Crimson700
                            isEndingSoon -> Amber700
                            else -> Emerald500
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("SmartAttendance QR", activeQr.qrJson))
                                onCopiedNotice("QR payload copied for emulator testing")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_qr_payload_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Code")
                        }
                        if (activeQr.isLive) {
                            Button(
                                onClick = onEndActiveSession,
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("end_active_session_button")
                            ) {
                                Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("End Now")
                            }
                        }
                    }
                }
            }
        }
    }
}
