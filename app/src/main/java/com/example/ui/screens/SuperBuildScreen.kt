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
import com.example.ui.SuperBuildViewModel
import com.example.ui.theme.BrightSilver
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.CrispLabel
import com.example.ui.theme.ElectricVolt
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PendingAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperBuildScreen(
    viewModel: SuperBuildViewModel,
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

    val tabs = listOf("Overview", "UCC 1–12", "LOIS Law", "BI & Forecast", "Collateral", "Edu & Ops")

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = ObsidianVoid,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ConsoleSurface, titleContentColor = CrispLabel),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("btn_super_build_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = CrispLabel)
                    }
                },
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.super_build_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "UCC · LOIS · BI · Collateral · Education · Sentinel",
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
            Surface(
                color = PendingAmber.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, PendingAmber.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = PendingAmber, modifier = Modifier.size(14.dp))
                    Text(
                        text = "Honest boundary: Token ≠ negotiable instrument · UCC-1 ≠ cash · AI ≠ licensed attorney",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispLabel
                    )
                }
            }

            if (state.isBusy || state.isGeneratingAi) {
                LinearProgressIndicator(
                    color = ElectricVolt,
                    modifier = Modifier.fillMaxWidth()
                )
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
                        modifier = Modifier.testTag("tab_super_$idx"),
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
                0 -> SuperBuildOverviewTab(state, viewModel, onNavigateToRoute)
                1 -> UccKnowledgeTab(state, viewModel)
                2 -> LoisLegalResearchTab(state, viewModel)
                3 -> BusinessIntelligenceTab(state, viewModel)
                4 -> CollateralAndWorkbenchTab(state, viewModel) { onNavigateToRoute("financial_instruments") }
                else -> EducationAndAutonomousOpsTab(state, viewModel)
            }
        }
    }

    val modalTitle: String?
    val modalBody: String?
    when {
        state.interAppJson != null -> {
            modalTitle = "Inter-App Shared API Contract (JSON)"
            modalBody = state.interAppJson
        }
        state.exportMarkdown != null -> {
            modalTitle = "Super Build Executive Dossier"
            modalBody = state.exportMarkdown
        }
        state.aiMemoText != null -> {
            modalTitle = state.aiMemoTitle
            modalBody = state.aiMemoText
        }
        else -> {
            modalTitle = null
            modalBody = null
        }
    }

    if (modalTitle != null && modalBody != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissModal,
            title = { Text(modalTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text(modalBody, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, modalTitle)
                        putExtra(Intent.EXTRA_TEXT, modalBody)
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
                    TextButton(onClick = { clipboard.setText(AnnotatedString(modalBody)) }) {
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
