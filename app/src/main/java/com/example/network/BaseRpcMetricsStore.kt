package com.example.network

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

data class RpcEndpointDescriptor(
    val name: String,
    val url: String
)

data class RpcNetworkObservation(
    val id: Long,
    val endpointUrl: String,
    val method: String,
    val httpCode: Int?,
    val latencyMs: Long,
    val isGatewayTimeout: Boolean,
    val errorMessage: String?,
    val timestamp: Long = System.currentTimeMillis()
)

object BaseRpcMetricsStore {
    val endpoints = listOf(
        RpcEndpointDescriptor("Official Base RPC", "https://mainnet.base.org"),
        RpcEndpointDescriptor("Alchemy Base Public", "https://base-mainnet.g.alchemy.com/public"),
        RpcEndpointDescriptor("1RPC Base", "https://public.1rpc.io/base"),
        RpcEndpointDescriptor("dRPC Base", "https://base.drpc.org")
    )

    private val _observations = MutableStateFlow<List<RpcNetworkObservation>>(emptyList())
    val observations: StateFlow<List<RpcNetworkObservation>> = _observations.asStateFlow()

    private val _totalRequests = MutableStateFlow(0)
    val totalRequests: StateFlow<Int> = _totalRequests.asStateFlow()

    private val _gatewayTimeouts = MutableStateFlow(0)
    val gatewayTimeouts: StateFlow<Int> = _gatewayTimeouts.asStateFlow()

    private val sequence = AtomicLong(0L)

    fun record(
        endpointUrl: String,
        method: String,
        httpCode: Int?,
        latencyMs: Long,
        errorMessage: String? = null
    ) {
        val isTimeout = httpCode == 502 || httpCode == 504 || httpCode == 408
        _totalRequests.update { it + 1 }
        if (isTimeout) {
            _gatewayTimeouts.update { it + 1 }
        }
        val entry = RpcNetworkObservation(
            id = sequence.incrementAndGet(),
            endpointUrl = endpointUrl,
            method = method,
            httpCode = httpCode,
            latencyMs = latencyMs,
            isGatewayTimeout = isTimeout,
            errorMessage = errorMessage
        )
        _observations.update { current -> (listOf(entry) + current).take(50) }
    }

    fun clear() {
        _observations.value = emptyList()
        _totalRequests.value = 0
        _gatewayTimeouts.value = 0
    }
}
