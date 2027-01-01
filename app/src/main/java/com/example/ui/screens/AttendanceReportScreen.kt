package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Class
import androidx.compose.material.icons.rounded.People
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
import com.example.data.AttendanceSession
import com.example.data.ClassRoom
import com.example.ui.components.AttendanceRecordCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatTile
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald700

@Composable
fun AttendanceReportScreen(
    classes: List<ClassRoom>,
    sessions: List<AttendanceSession>,
    records: List<AttendanceRecord>
) {
    var selectedClassId by remember { mutableStateOf<String?>(null) }

    val filteredRecords = remember(records, selectedClassId) {
        if (selectedClassId == null) records
        else records.filter { it.classId == selectedClassId }
    }
    val filteredSessionsCount = remember(sessions, selectedClassId) {
        if (selectedClassId == null) sessions.size
        else sessions.count { it.classId == selectedClassId }
    }
    val uniqueStudentsCount = remember(filteredRecords) {
        filteredRecords.map { it.studentUid }.distinct().size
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
                    text = "Attendance Reports",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Verified student check-ins across your classes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (classes.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedClassId == null,
                        onClick = { selectedClassId = null },
                        label = { Text("All Classes") },
                        modifier = Modifier.testTag("report_filter_all")
                    )
                    classes.forEach { classRoom ->
                        FilterChip(
                            selected = selectedClassId == classRoom.id,
                            onClick = { selectedClassId = classRoom.id },
                            label = { Text(classRoom.subjectName) },
                            modifier = Modifier.testTag("report_filter_${classRoom.id}")
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    label = "Present Scans",
                    value = filteredRecords.size.toString(),
                    icon = Icons.Rounded.CheckCircle,
                    tint = Emerald700,
                    containerColor = Emerald100,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Students",
                    value = uniqueStudentsCount.toString(),
                    icon = Icons.Rounded.People,
                    tint = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = "Sessions",
                    value = filteredSessionsCount.toString(),
                    icon = Icons.Rounded.Class,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (filteredRecords.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Assessment,
                    title = "No attendance records yet",
                    subtitle = "Records appear live as students scan your dynamic QR sessions."
                )
            }
        } else {
            items(filteredRecords, key = { it.id }) { record ->
                AttendanceRecordCard(
                    record = record,
                    showStudentName = true
                )
            }
        }
    }
}
