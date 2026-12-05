package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FinanceLedgerEntryEntity
import com.example.ui.theme.BrightSilver
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.CrispLabel
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.PendingAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class JournalEntry(
    val id: Long,
    val entryNumber: String,
    val dateMillis: Long,
    val accountCode: String,
    val accountName: String,
    val accountType: String, // "Assets", "Liabilities", "Revenue", "Expenses"
    val debitUsd: Double,
    val creditUsd: Double,
    val memo: String,
    val department: String,
    val status: String,
    val referenceCode: String
) {
    companion object {
        fun fromFinanceEntity(entity: FinanceLedgerEntryEntity): JournalEntry {
            val code = entity.accountCode.trim()
            val type = when {
                code.startsWith("1") -> "Assets"
                code.startsWith("2") || code.startsWith("3") -> "Liabilities"
                code.startsWith("4") || entity.entryType.equals("REVENUE", ignoreCase = true) -> "Revenue"
                else -> "Expenses"
            }
            // For general ledger table presentation, classify debits and credits based on account type / entry type
            val isDebit = type == "Assets" || type == "Expenses"
            val debit = if (isDebit) entity.amountUsd else 0.0
            val credit = if (!isDebit) entity.amountUsd else 0.0

            return JournalEntry(
                id = entity.id,
                entryNumber = entity.referenceCode.ifBlank { "JE-${1000 + entity.id}" },
                dateMillis = entity.entryDateMillis,
                accountCode = code,
                accountName = entity.accountName,
                accountType = type,
                debitUsd = debit,
                creditUsd = credit,
                memo = entity.memo.ifBlank { entity.counterparty },
                department = entity.department,
                status = entity.status,
                referenceCode = entity.referenceCode
            )
        }
    }
}

private enum class LedgerFilter(val label: String) {
    ALL("All"),
    ASSETS("Assets"),
    LIABILITIES("Liabilities"),
    REVENUE("Revenue"),
    EXPENSES("Expenses")
}

/**
 * Phase 1 Universal Ledger Dashboard rendering a table/list of [JournalEntry] records
 * with filterable views by account type (Assets, Liabilities, Revenue, Expenses) and
 * double-entry trial balance summary totals.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UniversalLedgerDashboard(
    ledgerEntries: List<FinanceLedgerEntryEntity>,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(LedgerFilter.ALL) }

    val entries = remember(ledgerEntries) {
        ledgerEntries.map { JournalEntry.fromFinanceEntity(it) }
    }

    val filteredEntries = remember(entries, selectedFilter) {
        when (selectedFilter) {
            LedgerFilter.ALL -> entries
            LedgerFilter.ASSETS -> entries.filter { it.accountType.equals("Assets", true) }
            LedgerFilter.LIABILITIES -> entries.filter { it.accountType.equals("Liabilities", true) }
            LedgerFilter.REVENUE -> entries.filter { it.accountType.equals("Revenue", true) }
            LedgerFilter.EXPENSES -> entries.filter { it.accountType.equals("Expenses", true) }
        }
    }

    val totalDebits = remember(entries) { entries.sumOf { it.debitUsd } }
    val totalCredits = remember(entries) { entries.sumOf { it.creditUsd } }
    val isBalanced = kotlin.math.abs(totalDebits - totalCredits) < 0.01

    TerminalCard(
        modifier = modifier.fillMaxWidth().testTag("universal_ledger_dashboard"),
        highlightBorder = true
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Filled.AccountBalance,
                    contentDescription = "Universal Ledger",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "UNIVERSAL LEDGER (PHASE 1)",
                        style = MaterialTheme.typography.titleSmall,
                        color = CrispLabel,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Double-Entry Accounting & Trial Balance",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrightSilver
                    )
                }
            }
            StatusPill(
                label = if (isBalanced) "BALANCED" else "UNBALANCED",
                tone = if (isBalanced) StatusTone.SUCCESS else StatusTone.ERROR
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile(
                label = "TOTAL DEBITS",
                value = formatUsd(totalDebits),
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "TOTAL CREDITS",
                value = formatUsd(totalCredits),
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "POSTED ENTRIES",
                value = "${entries.size}",
                valueColor = ElectricVolt,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(10.dp))

        // Account Type Filter Chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LedgerFilter.entries.forEach { filterMode ->
                val count = when (filterMode) {
                    LedgerFilter.ALL -> entries.size
                    LedgerFilter.ASSETS -> entries.count { it.accountType.equals("Assets", true) }
                    LedgerFilter.LIABILITIES -> entries.count { it.accountType.equals("Liabilities", true) }
                    LedgerFilter.REVENUE -> entries.count { it.accountType.equals("Revenue", true) }
                    LedgerFilter.EXPENSES -> entries.count { it.accountType.equals("Expenses", true) }
                }
                FilterChip(
                    selected = selectedFilter == filterMode,
                    onClick = { selectedFilter = filterMode },
                    label = { Text("${filterMode.label} ($count)") },
                    modifier = Modifier.testTag("ledger_filter_${filterMode.name.lowercase(Locale.US)}")
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (filteredEntries.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "No journal entries found for account type '${selectedFilter.label}'. Seed baseline finance or post a ledger entry to view records.",
                style = MaterialTheme.typography.bodySmall,
                color = BrightSilver
            )
        } else {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = HairlineBorder)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filteredEntries.forEach { entry ->
                    JournalEntryItemCard(entry = entry)
                }
            }
        }
    }
}

@Composable
private fun JournalEntryItemCard(entry: JournalEntry) {
    val dateFormatter = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
    val dateStr = dateFormatter.format(Date(entry.dateMillis))

    Surface(
        shape = MaterialTheme.shapes.small,
        color = ConsoleSurface,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("journal_entry_row_${entry.id}")
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        label = entry.accountType.uppercase(Locale.US),
                        tone = when (entry.accountType) {
                            "Assets" -> StatusTone.SUCCESS
                            "Revenue" -> StatusTone.VOLT
                            "Liabilities" -> StatusTone.WARNING
                            else -> StatusTone.NEUTRAL
                        }
                    )
                    Text(
                        text = "[${entry.accountCode}] ${entry.accountName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrispLabel,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = BrightSilver
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.memo.ifBlank { "General Ledger Posting" },
                    style = MaterialTheme.typography.bodySmall,
                    color = BrightSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (entry.debitUsd > 0.0) {
                        Text(
                            text = "Dr: ${formatUsd(entry.debitUsd)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ElectricVolt,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (entry.creditUsd > 0.0) {
                        Text(
                            text = "Cr: ${formatUsd(entry.creditUsd)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ConfirmedEmerald,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
