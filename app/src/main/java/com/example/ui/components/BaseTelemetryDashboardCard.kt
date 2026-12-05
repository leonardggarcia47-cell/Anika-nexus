package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.wallet.BaseTelemetryResult

@Composable
fun BaseTelemetryDashboardCard(
    telemetry: BaseTelemetryResult?,
    isFetching: Boolean,
    onRefresh: () -> Unit
) {
    TerminalCard(highlightBorder = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = "Base Mainnet Telemetry",
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "BASE MAINNET (8453) TELEMETRY",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            StatusPill(
                label = if (telemetry != null) "LIVE L2" else "OFFLINE",
                tone = if (telemetry != null) StatusTone.SUCCESS else StatusTone.ERROR
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (isFetching && telemetry == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.width(10.dp))
                Text("Fetching Base Mainnet telemetry...", style = MaterialTheme.typography.bodyMedium)
            }
        } else if (telemetry != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    label = "BLOCK HEIGHT",
                    value = "#${telemetry.blockHeight}",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "GAS PRICE",
                    value = "${telemetry.gasPriceGwei} Gwei",
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "PENDING TX",
                    value = "${telemetry.pendingTxCount}",
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Text(
                text = "Telemetry unavailable. Check network connection.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onRefresh,
            enabled = !isFetching,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("refresh_telemetry_button")
        ) {
            Icon(imageVector = Icons.Filled.Refresh, contentDescription = "Refresh Telemetry")
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isFetching) "Refreshing Telemetry..." else "Refresh Telemetry")
        }
    }
}
