package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AttendanceRecord
import com.example.ui.components.AttendanceRecordCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatTile
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald700

@Composable
fun AttendanceHistoryScreen(
    records: List<AttendanceRecord>
) {
    val subjects = remember(records) {
        records.map { it.subjectName }.distinct().sorted()
    }
    var selectedSubject by remember { mutableStateOf<String?>(null) }

    val filteredRecords = remember(records, selectedSubject) {
        if (selectedSubject == null) records
        else records.filter { it.subjectName == selectedSubject }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Attendance History",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Your subject-wise verified classroom attendance log.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatTile(
                    label = "Present",
                    value = filteredRecords.size.toString(),
                    icon = Icons.Rounded.CheckCircle,
                    tint = Emerald700,
                    containerColor = Emerald100,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Subjects",
                    value = subjects.size.toString(),
                    icon = Icons.Rounded.Book,
                    tint = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (subjects.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedSubject == null,
                        onClick = { selectedSubject = null },
                        label = { Text("All Subjects") },
                        modifier = Modifier.testTag("history_filter_all")
                    )
                    subjects.forEach { subject ->
                        FilterChip(
                            selected = selectedSubject == subject,
                            onClick = { selectedSubject = subject },
                            label = { Text(subject) },
                            modifier = Modifier.testTag("history_filter_${subject.replace(' ', '_')}")
                        )
                    }
                }
            }
        }

        if (filteredRecords.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "No records found",
                    subtitle = "Scan a teacher's live QR code to build your attendance log."
                )
            }
        } else {
            items(filteredRecords, key = { it.id }) { record ->
                AttendanceRecordCard(
                    record = record,
                    showStudentName = false
                )
            }
        }
    }
}
