package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.example.ui.RevenueEngineViewModel
import com.example.ui.theme.BrightSilver
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.CrispLabel
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.ObsidianVoid

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RevenueEngineScreen(
    viewModel: RevenueEngineViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToRoute: (String) -> Unit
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

    val tabs = listOf("Master Control", "Dashboard", "Catalog & Site", "Leads & CRM", "Checkout", "Service & Refunds", "Muse AI")

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = ObsidianVoid,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ConsoleSurface, titleContentColor = CrispLabel),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("btn_revenue_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = CrispLabel)
                    }
                },
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.revenue_engine_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "ANIKA AI BUSINESS AUTOMATION · v1.0",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrightSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            PaymentModeSafetyBanner(
                mode = state.activePaymentMode,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
            if (state.isBusy || state.isGeneratingAi) {
                LinearProgressIndicator(color = ElectricVolt, modifier = Modifier.fillMaxWidth())
            }
            ScrollableTabRow(
                selectedTabIndex = state.selectedTab,
                containerColor = ConsoleSurface,
                contentColor = ElectricVolt,
                edgePadding = 8.dp,
                indicator = { positions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(positions[state.selectedTab]),
                        color = ElectricVolt
                    )
                }
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = state.selectedTab == idx,
                        onClick = { viewModel.selectTab(idx) },
                        modifier = Modifier.testTag("tab_rev_$idx"),
                        text = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.selectedTab == idx) ElectricVolt else BrightSilver,
                                fontWeight = if (state.selectedTab == idx) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            when (state.selectedTab) {
                0 -> MasterControlOperatingTab(state, viewModel, onNavigateToRoute)
                1 -> RevenueDashboardTab(state, viewModel, onNavigateToRoute)
                2 -> RevenueCatalogTab(state, viewModel)
                3 -> RevenueLeadsAndCrmTab(state, viewModel)
                4 -> RevenueCheckoutAndBillingTab(state, viewModel)
                5 -> RevenueServiceAndRefundsTab(state, viewModel)
                else -> AutonomousMuseCommercialTab(state, viewModel)
            }
        }
    }

    val mTitle = state.modalTitle
    val mBody = state.modalBody
    if (mTitle != null && mBody != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissModal,
            title = { Text(mTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text(mBody, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, mTitle)
                        putExtra(Intent.EXTRA_TEXT, mBody)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share"))
                }) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { clipboard.setText(AnnotatedString(mBody)) }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy")
                    }
                    TextButton(onClick = viewModel::dismissModal) { Text("Close") }
                }
            }
        )
    }
}
