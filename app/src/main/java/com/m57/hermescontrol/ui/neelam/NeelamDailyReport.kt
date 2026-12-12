package com.m57.hermescontrol.ui.neelam

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyReportMetrics(
    val total: Int,
    val done: Int,
    val failed: Int,
    val pending: Int,
    val running: Int,
)

data class DailyReport(
    val metrics: DailyReportMetrics,
    val highlights: List<NeelamTask>,
    val markdown: String,
)

/**
 * Local, instant report derived only from today's persisted tasks. No network
 * call is required; the optional AI Brief layer adds an executive recap on top.
 */
object NeelamDailyReport {
    fun buildLocalReport(
        tasks: List<NeelamTask>,
        now: Long = System.currentTimeMillis(),
    ): DailyReport {
        val start = startOfDay(now)
        val today = tasks.filter { it.createdAt >= start && it.createdAt <= now }
        val done = today.count { it.status == TaskStatus.DONE }
        val failed = today.count { it.status == TaskStatus.FAILED }
        val pending = today.count { it.status == TaskStatus.PENDING }
        val running = today.count { it.status == TaskStatus.RUNNING }

        val highlights =
            today
                .filter { it.status == TaskStatus.DONE && !it.resultSummary.isNullOrBlank() }
                .sortedByDescending { it.completedAt ?: it.createdAt }
                .take(4)

        val agents =
            NeelamAgent.entries
                .map { agent ->
                    agent to today.count { it.agent == agent }
                }.filter { it.second > 0 }

        val date = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(now))
        val markdown =
            buildString {
                appendLine("# Neelam Daily Report — $date")
                appendLine()
                appendLine("**Total:** ${today.size}  ")
                appendLine("**Done:** $done  ")
                appendLine("**Failed:** $failed  ")
                appendLine("**Pending:** $pending  ")
                if (running > 0) appendLine("**Running:** $running")
                appendLine()
                appendLine("## By Agent")
                if (agents.isEmpty()) {
                    appendLine("- No agent activity today.")
                } else {
                    agents.forEach { (agent, count) -> appendLine("- ${agent.label}: $count") }
                }
                appendLine()
                appendLine("## Completed")
                if (highlights.isEmpty()) {
                    appendLine("- No completed tasks with a summary yet.")
                } else {
                    highlights.forEach { task ->
                        val summary = task.resultSummary!!.replace('\n', ' ').take(240)
                        appendLine("- **${task.title}** — $summary")
                    }
                }
            }.trim()

        return DailyReport(
            metrics =
                DailyReportMetrics(
                    total = today.size,
                    done = done,
                    failed = failed,
                    pending = pending,
                    running = running,
                ),
            highlights = highlights,
            markdown = markdown,
        )
    }

    private fun startOfDay(now: Long): Long =
        Calendar
            .getInstance()
            .apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
}
