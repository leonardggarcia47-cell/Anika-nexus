package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.FinancialInstrumentEngine
import com.example.ui.FinancialInstrumentsViewModel
import com.example.ui.components.MetricTile
import com.example.ui.theme.ConfirmedEmerald
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberSurface

private val FinancialTabs = listOf(
    "1 · Factory",
    "2 · Validation & Registry",
    "3 · Transfer Exchange",
    "4 · Vaults & Withdrawals",
    "5 · Settlement & Audit"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinancialInstrumentsScreen(
    viewModel: FinancialInstrumentsViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    LaunchedEffect(state.errorMessage, state.infoMessage) {
        val msg = state.errorMessage ?: state.infoMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_financial_instruments"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_fin_instruments_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.phone_back_cd)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.financial_instruments_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Universal Vault Network · UCC Art. 3/9 · Base L2 · Room v8",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Mandatory accounting & legal separation notice
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                color = PendingAmberSurface,
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = "Accounting and legal boundary notice",
                        tint = PendingAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Face value, collateral & paper IP ≠ withdrawable cash · Token ≠ negotiable instrument",
                        style = MaterialTheme.typography.labelSmall,
                        color = PendingAmber,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // KPI Row
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1.1f)) {
                        Text("WITHDRAWABLE", style = MaterialTheme.typography.labelSmall, color = ConfirmedEmerald)
                        Text(
                            text = FinancialInstrumentEngine.formatUsdFromCents(state.balances.withdrawableBalanceCents),
                            style = MaterialTheme.typography.titleSmall,
                            color = ConfirmedEmerald,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    MetricTile(
                        label = "FACE VALUE",
                        value = FinancialInstrumentEngine.formatUsdFromCents(state.balances.instrumentFaceValueCents),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "COLLATERAL",
                        value = FinancialInstrumentEngine.formatUsdFromCents(state.balances.pledgedCollateralCents),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "ITEMS",
                        value = "${state.instruments.size}",
                        modifier = Modifier.weight(0.55f)
                    )
                }
            }

            if (state.isBusy || state.isGeneratingAi) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                if (state.busyLabel.isNotBlank() || state.isGeneratingAi) {
                    Text(
                        text = if (state.isGeneratingAi) "Generating operational compliance checklist…" else state.busyLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }
            }

            ScrollableTabRow(
                selectedTabIndex = state.selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                edgePadding = 8.dp,
                indicator = { tabPositions ->
                    if (state.selectedTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[state.selectedTab]),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            ) {
                FinancialTabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = state.selectedTab == idx,
                        onClick = { viewModel.selectTab(idx) },
                        text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("fin_tab_$idx")
                    )
                }
            }

            when (state.selectedTab) {
                0 -> InstrumentFactoryTab(
                    isBusy = state.isBusy,
                    onCreateInstrument = viewModel::createInstrument
                )
                1 -> ValidationAndRegistryTab(
                    state = state,
                    onSetDivisionFilter = viewModel::setDivisionFilter,
                    onSelectInstrument = viewModel::selectInstrument,
                    onAdvanceLifecycle = viewModel::advanceLifecycle,
                    onReleaseCollateral = viewModel::releaseCollateralAuthorized,
                    onSyncFirestore = viewModel::syncToFirestore,
                    onRequestGeminiReview = viewModel::runGeminiComplianceReview
                )
                2 -> TransferExchangeTab(
                    state = state,
                    onSelectInstrument = viewModel::selectInstrument,
                    onRecordTransfer = viewModel::recordTransferOrEndorsement
                )
                3 -> UniversalVaultsAndWithdrawalsTab(
                    state = state,
                    onRecordDeposit = viewModel::recordVerifiedVaultDeposit,
                    onSimulateWithdrawal = viewModel::previewWithdrawalPreflight,
                    onSubmitWithdrawal = viewModel::submitWithdrawalRequest,
                    onDecideWithdrawal = viewModel::decideWithdrawal,
                    onConfirmReceipt = viewModel::confirmExternalWithdrawalReceipt
                )
                4 -> SettlementAndAuditTab(
                    state = state,
                    onRecordPayment = viewModel::recordInstrumentPayment,
                    onEscalateException = viewModel::advanceLifecycle,
                    onAttachBaseAnchor = viewModel::attachBaseOnChainReference,
                    onVerifyAuditChain = viewModel::verifyAuditChain,
                    onOpenBridgeJson = viewModel::openBridgeJsonExport,
                    onOpenExecutiveReport = viewModel::openExecutiveReport
                )
            }
        }
    }

    val modalData: Pair<String, String>? = when {
        state.exportMarkdown != null -> "Executive Financial Dossier" to state.exportMarkdown!!
        state.bridgeJson != null -> "Cross-App Bridge JSON (App 1 / App 2)" to state.bridgeJson!!
        state.aiComplianceNote != null -> "AI Operational Compliance Checklist" to state.aiComplianceNote!!
        else -> null
    }

    modalData?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = viewModel::dismissModals,
            title = { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
            },
            confirmButton = {
                Row {
                    TextButton(
                        onClick = { clipboard.setText(AnnotatedString(body)) },
                        modifier = Modifier.testTag("btn_modal_copy")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy text", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy")
                    }
                    TextButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, title)
                                putExtra(Intent.EXTRA_TEXT, body)
                            }
                            runCatching { context.startActivity(Intent.createChooser(sendIntent, title)) }
                        },
                        modifier = Modifier.testTag("btn_modal_share")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share text", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share")
                    }
                    TextButton(
                        onClick = viewModel::dismissModals,
                        modifier = Modifier.testTag("btn_modal_close")
                    ) {
                        Text("Close")
                    }
                }
            }
        )
    }
}
