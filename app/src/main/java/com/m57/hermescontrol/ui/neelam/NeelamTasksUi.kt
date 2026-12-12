package com.m57.hermescontrol.ui.neelam

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.theme.NeelamCyan
import com.m57.hermescontrol.theme.NeelamEmerald
import com.m57.hermescontrol.theme.NeelamStatusOffline
import com.m57.hermescontrol.theme.NeelamSurface
import com.m57.hermescontrol.theme.NeelamText
import com.m57.hermescontrol.theme.NeelamTextMuted

@Composable
fun TodoCard(
    modifier: Modifier = Modifier,
    tasks: List<NeelamTask>,
    onAdd: () -> Unit,
    onRun: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val pending = tasks.count { it.status == TaskStatus.PENDING || it.status == TaskStatus.RUNNING }
    NeelamCard(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "TO-DO LIST",
                color = NeelamText,
                fontSize = 11.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                letterSpacing = 1.1.sp,
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier.size(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = pending.toString(),
                    color = NeelamEmerald,
                    fontSize = 10.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                )
            }
            Text("open", color = NeelamTextMuted, fontSize = 10.sp)
            TextButton(
                onClick = onAdd,
                contentPadding =
                    androidx.compose.foundation.layout
                        .PaddingValues(vertical = 2.dp),
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = "Add task",
                    tint = NeelamCyan,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Add", color = NeelamCyan, fontSize = 10.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (tasks.isEmpty()) {
            Text(
                "Nothing for today",
                color = NeelamText,
                fontSize = 12.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            )
            Text("Tap Add to queue a task", color = NeelamTextMuted, fontSize = 10.sp)
        } else {
            tasks.take(4).forEachIndexed { index, task ->
                TaskRow(
                    task = task,
                    onRun = onRun,
                    onRetry = onRetry,
                    onDelete = onDelete,
                )
                if (index != 3 && index != tasks.take(4).lastIndex) Spacer(Modifier.height(8.dp))
            }
            if (tasks.size > 4) {
                Text("+${tasks.size - 4} more", color = NeelamTextMuted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun TaskRow(
    task: NeelamTask,
    onRun: (String) -> Unit,
    onRetry: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = task.agent.label,
                color = NeelamCyan,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            StatusPill(task.status)
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = task.title,
            color = NeelamText,
            fontSize = 12.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val summary = task.resultSummary
        if (!summary.isNullOrBlank()) {
            Text(
                text = summary.replace('\n', ' ').take(180),
                color = NeelamTextMuted,
                fontSize = 10.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
        ) {
            when (task.status) {
                TaskStatus.PENDING, TaskStatus.RUNNING -> {
                    TextButton(
                        onClick = { onRun(task.id) },
                        enabled = task.status != TaskStatus.RUNNING,
                        contentPadding =
                            androidx.compose.foundation.layout
                                .PaddingValues(vertical = 0.dp),
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = "Run task",
                            tint = NeelamCyan,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(2.dp))
                        Text("Run", color = NeelamCyan, fontSize = 10.sp)
                    }
                }

                TaskStatus.FAILED -> {
                    TextButton(
                        onClick = { onRetry(task.id) },
                        contentPadding =
                            androidx.compose.foundation.layout
                                .PaddingValues(vertical = 0.dp),
                    ) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "Retry task",
                            tint = NeelamCyan,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(2.dp))
                        Text("Retry", color = NeelamCyan, fontSize = 10.sp)
                    }
                }

                TaskStatus.DONE -> {
                    Unit
                }
            }
            IconButton(
                onClick = { onDelete(task.id) },
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Delete task",
                    tint = NeelamTextMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun StatusPill(status: TaskStatus) {
    val color =
        when (status) {
            TaskStatus.DONE -> NeelamEmerald
            TaskStatus.FAILED -> NeelamStatusOffline
            TaskStatus.RUNNING -> NeelamCyan
            TaskStatus.PENDING -> NeelamTextMuted
        }
    Text(
        text = status.name,
        color = color,
        fontSize = 8.sp,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        modifier =
            Modifier
                .background(color.copy(alpha = 0.14f), CircleShape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
fun TaskAddDialog(
    onDismiss: () -> Unit,
    onAdd: (String, NeelamAgent?) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var agent by remember { mutableStateOf<NeelamAgent?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) onAdd(title.trim(), agent)
                    onDismiss()
                },
                enabled = title.isNotBlank(),
            ) {
                Text("Add", color = NeelamCyan)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = NeelamTextMuted)
            }
        },
        title = {
            Text(
                "New Task",
                color = NeelamText,
                fontSize = 15.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What needs to be done?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Agent", color = NeelamTextMuted, fontSize = 10.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NeelamAgent.entries.forEach { candidate ->
                        FilterChip(
                            selected = agent == candidate,
                            onClick = { agent = if (agent == candidate) null else candidate },
                            label = { Text(candidate.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
            }
        },
    )
}

@Composable
fun DailyReportDialog(
    report: DailyReport,
    aiBrief: String?,
    loading: Boolean,
    onGenerateAi: () -> Unit,
    onReadAloud: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = onGenerateAi,
                enabled = !loading,
            ) {
                Text(if (loading) "Generating..." else "AI Brief", color = if (loading) NeelamTextMuted else NeelamCyan)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = NeelamTextMuted)
            }
        },
        title = {
            Text(
                "DAILY REPORT",
                color = NeelamText,
                fontSize = 13.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                letterSpacing = 1.5.sp,
            )
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Stat("Total", report.metrics.total)
                    Stat("Done", report.metrics.done)
                    Stat("Failed", report.metrics.failed)
                    Stat("Pending", report.metrics.pending)
                }
                Text(
                    text = report.markdown,
                    color = NeelamTextMuted,
                    fontSize = 11.sp,
                )
                if (loading) {
                    Text("AI brief generating…", color = NeelamCyan, fontSize = 11.sp)
                }
                aiBrief?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = "AI BRIEF",
                        color = NeelamCyan,
                        fontSize = 10.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    )
                    Text(text = it, color = NeelamText, fontSize = 11.sp)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onReadAloud) { Text("Read Aloud", color = NeelamCyan) }
                    TextButton(onClick = onCopy) { Text("Copy", color = NeelamCyan) }
                    TextButton(onClick = onShare) { Text("Share", color = NeelamCyan) }
                }
            }
        },
    )
}

@Composable
private fun Stat(
    label: String,
    value: Int,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toString(),
            color = NeelamText,
            fontSize = 16.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        )
        Text(text = label, color = NeelamTextMuted, fontSize = 9.sp)
    }
}

internal fun copyToClipboard(
    context: Context,
    text: String,
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Neelam Daily Report", text))
    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
}

internal fun shareReport(
    context: Context,
    text: String,
) {
    val send =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
    runCatching { context.startActivity(Intent.createChooser(send, "Share daily report")) }
}
