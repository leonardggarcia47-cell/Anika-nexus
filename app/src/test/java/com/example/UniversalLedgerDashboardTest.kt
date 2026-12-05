package com.example

import com.example.data.local.FinanceLedgerEntryEntity
import com.example.ui.components.JournalEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UniversalLedgerDashboardTest {

    @Test
    fun testJournalEntryClassificationAndAccountTypes() {
        val assetEntity = FinanceLedgerEntryEntity(
            id = 1L,
            entryType = "TRANSFER",
            accountCode = "1000",
            accountName = "Operating Treasury Cash",
            department = "Executive",
            counterparty = "Bank Deposit",
            amountUsd = 50_000.0,
            memo = "Initial deposit",
            referenceCode = "TR-100",
            status = "POSTED"
        )
        val liabilityEntity = FinanceLedgerEntryEntity(
            id = 2L,
            entryType = "RESERVE",
            accountCode = "2100",
            accountName = "Tax & Compliance Reserve",
            department = "Executive",
            counterparty = "IRS / WA State",
            amountUsd = 5_000.0,
            memo = "Quarterly reserve",
            referenceCode = "TAX-210",
            status = "POSTED"
        )
        val revenueEntity = FinanceLedgerEntryEntity(
            id = 3L,
            entryType = "REVENUE",
            accountCode = "4000",
            accountName = "Streaming Royalties",
            department = "Garcia Sounds",
            counterparty = "Suno / Spotify",
            amountUsd = 12_000.0,
            memo = "Royalty distribution",
            referenceCode = "REV-400",
            status = "RECONCILED"
        )
        val expenseEntity = FinanceLedgerEntryEntity(
            id = 4L,
            entryType = "EXPENSE",
            accountCode = "5000",
            accountName = "Google Cloud & Gemini Compute",
            department = "Google Cloud",
            counterparty = "Google Cloud Platform",
            amountUsd = 1_500.0,
            memo = "Cloud inference infra",
            referenceCode = "EXP-500",
            status = "POSTED"
        )

        val je1 = JournalEntry.fromFinanceEntity(assetEntity)
        assertEquals("Assets", je1.accountType)
        assertEquals(50_000.0, je1.debitUsd, 0.01)
        assertEquals(0.0, je1.creditUsd, 0.01)

        val je2 = JournalEntry.fromFinanceEntity(liabilityEntity)
        assertEquals("Liabilities", je2.accountType)
        assertEquals(0.0, je2.debitUsd, 0.01)
        assertEquals(5_000.0, je2.creditUsd, 0.01)

        val je3 = JournalEntry.fromFinanceEntity(revenueEntity)
        assertEquals("Revenue", je3.accountType)
        assertEquals(0.0, je3.debitUsd, 0.01)
        assertEquals(12_000.0, je3.creditUsd, 0.01)

        val je4 = JournalEntry.fromFinanceEntity(expenseEntity)
        assertEquals("Expenses", je4.accountType)
        assertEquals(1_500.0, je4.debitUsd, 0.01)
        assertEquals(0.0, je4.creditUsd, 0.01)
    }
}
