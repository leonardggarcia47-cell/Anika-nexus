package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.AnikaConstants
import com.example.network.BaseMainnetRpcClient
import com.example.network.BaseRpcMetricsStore
import com.example.network.RpcCallResult
import com.example.network.WalletChainSnapshot
import com.example.wallet.AccountMatchStatus
import com.example.wallet.CoinbaseCallbackUriParser
import com.example.wallet.CoinbaseConnectionStatus
import com.example.wallet.CoinbaseEip6963Probe
import com.example.wallet.Eip6963EventType
import com.example.wallet.SdkAccountMatcher
import com.example.wallet.WalletConnectionStateStore
import com.example.wallet.WalletProviderSource
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal
import java.math.BigInteger
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WalletConnectionSyncAuditTest {

    companion object {
        private const val TARGET_CHECKSUM = "0x2E85106E70B556bc88dd36131A2650b1bd81dF16"
        private const val TARGET_LOWER = "0x2e85106e70b556bc88dd36131a2650b1bd81df16"
        private const val OTHER_CHECKSUM = "0x000000000000000000000000000000000000dEaD"
        private const val ZERO_ADDRESS = "0x0000000000000000000000000000000000000000"
    }

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("anika_wallet_session_state", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        WalletConnectionStateStore.resetForTesting()
        BaseRpcMetricsStore.clear()
    }

    @After
    fun tearDown() {
        WalletConnectionStateStore.resetForTesting()
        BaseRpcMetricsStore.clear()
    }

    @Test
    fun callbackParser_extractsAndChecksumsAddressAcrossUriFormats() {
        val uris = listOf(
            "anikanexus://wallet-callback?address=$TARGET_LOWER",
            "anikainc://wallet-callback?selectedAddress=$TARGET_LOWER&chainId=8453",
            "coinbase://wallet-callback#address=$TARGET_LOWER",
            "cbwallet://callback/accounts/$TARGET_LOWER",
            "anikanexus://wallet-callback?accounts=$TARGET_LOWER,$OTHER_CHECKSUM",
            "anikanexus://wallet-callback?result=%7B%22accounts%22%3A%5B%22$TARGET_LOWER%22%5D%7D",
            "anikanexus://wallet-callback?data=%7B%22wallet%22%3A%22$TARGET_LOWER%22%7D"
        )
        uris.forEach { uri ->
            assertEquals("Failed for URI: $uri", TARGET_CHECKSUM, CoinbaseCallbackUriParser.extractAddressFromUriString(uri))
        }
    }

    @Test
    fun callbackParser_rejectsUnsupportedSchemesAndInvalidAddresses() {
        assertNull(CoinbaseCallbackUriParser.extractAddressFromUriString("https://evil.example/cb?address=$TARGET_CHECKSUM"))
        assertNull(CoinbaseCallbackUriParser.extractAddressFromUriString("javascript:alert(1)"))
        assertNull(CoinbaseCallbackUriParser.extractAddressFromUriString("anikanexus://wallet-callback?address=not_an_address"))
        assertNull(CoinbaseCallbackUriParser.extractAddressFromUriString("anikanexus://wallet-callback?address=0x1234"))
        assertNull(CoinbaseCallbackUriParser.extractAddressFromUriString("anikanexus://wallet-callback?address=$ZERO_ADDRESS"))
        assertNull(CoinbaseCallbackUriParser.extractAddressFromUriString(null))
        assertNull(CoinbaseCallbackUriParser.extractAddressFromUriString(""))
    }

    @Test
    fun sharedStore_synchronouslyTransitionsAndGuardsStaleSnapshots() {
        // Connect via Coinbase callback (lowercase input -> EIP-55 checksum)
        val connected = WalletConnectionStateStore.onCoinbaseCallbackConnected(TARGET_LOWER).getOrThrow()
        assertEquals(TARGET_CHECKSUM, connected.activeAddress)
        assertEquals(TARGET_CHECKSUM, connected.coinbaseSessionAddress)
        assertEquals(WalletProviderSource.COINBASE_CALLBACK, connected.providerSource)
        assertTrue(connected.isProviderConnected)
        val revConnected = connected.revision

        // Commit matching RPC snapshot
        val targetSnap = WalletChainSnapshot(
            address = TARGET_LOWER,
            ethBalance = BigDecimal("1.25"),
            weiBalance = BigInteger("1250000000000000000"),
            transactionCount = 12L,
            latestBlockNumber = 22_000_000L,
            endpointUsed = "https://base-mainnet.g.alchemy.com/public",
            chainId = AnikaConstants.BASE_CHAIN_ID
        )
        assertTrue(WalletConnectionStateStore.onRpcSnapshotFetched(revConnected, targetSnap))
        assertEquals(TARGET_CHECKSUM, WalletConnectionStateStore.session.value.rpcSnapshot?.address)
        assertTrue(WalletConnectionStateStore.session.value.snapshotMatchesActiveAddress)

        // Manual UI edit changes activeAddress & clears stale snapshot while preserving connectedProviderAddress
        val edited = WalletConnectionStateStore.onUiAddressEdited(OTHER_CHECKSUM)
        assertEquals(OTHER_CHECKSUM, edited.activeAddress)
        assertEquals(TARGET_CHECKSUM, edited.coinbaseSessionAddress)
        assertNull("Old wallet snapshot must be cleared on address switch", edited.rpcSnapshot)
        assertEquals(
            AccountMatchStatus.MISMATCH,
            SdkAccountMatcher.evaluateAccountMatch(edited.activeAddress, edited.coinbaseSessionAddress)
        )

        // Late RPC snapshot from prior wallet / revision MUST be rejected
        assertFalse(WalletConnectionStateStore.onRpcSnapshotFetched(revConnected, targetSnap))
        assertNull(WalletConnectionStateStore.session.value.rpcSnapshot)

        // Disconnect clears provider session and snapshot
        val disconnected = WalletConnectionStateStore.onDisconnected()
        assertNull(disconnected.connectedProviderAddress)
        assertNull(disconnected.coinbaseSessionAddress)
        assertEquals(WalletProviderSource.NONE, disconnected.providerSource)
        assertNull(disconnected.rpcSnapshot)
        assertFalse(disconnected.isProviderConnected)
    }

    @Test
    fun sharedStore_persistsPublicCallbackSessionWithoutOverwritingNewColdLaunchCallback() {
        WalletConnectionStateStore.onCoinbaseCallbackConnected(TARGET_LOWER, context).getOrThrow()

        // Simulate cold process restart
        WalletConnectionStateStore.resetForTesting()
        val restored = WalletConnectionStateStore.restorePersistedSession(context)
        assertEquals(TARGET_CHECKSUM, restored.activeAddress)
        assertEquals(TARGET_CHECKSUM, restored.coinbaseSessionAddress)
        assertEquals(WalletProviderSource.COINBASE_CALLBACK, restored.providerSource)

        // Local keystore signers MUST NOT be restored as unlocked active providers
        WalletConnectionStateStore.onLocalSignerActivated(OTHER_CHECKSUM, WalletProviderSource.EMBEDDED_KEYSTORE, context).getOrThrow()
        WalletConnectionStateStore.resetForTesting()
        val afterLocalRestart = WalletConnectionStateStore.restorePersistedSession(context)
        assertNull(afterLocalRestart.connectedProviderAddress)
        assertEquals(WalletProviderSource.NONE, afterLocalRestart.providerSource)

        // A cold-launch deep-link callback committed BEFORE restorePersistedSession must win
        WalletConnectionStateStore.onCoinbaseCallbackConnected(OTHER_CHECKSUM, context).getOrThrow()
        WalletConnectionStateStore.resetForTesting()
        WalletConnectionStateStore.onCoinbaseCallbackConnected(TARGET_CHECKSUM, context).getOrThrow()
        val winner = WalletConnectionStateStore.restorePersistedSession(context)
        assertEquals(TARGET_CHECKSUM, winner.coinbaseSessionAddress)
    }

    @Test
    fun rpcClient_failsOverPinsHealthyEndpointAndChecksumsAddress() = runTest {
        val primary = BaseRpcMetricsStore.endpoints[0].url
        val secondary = BaseRpcMetricsStore.endpoints[1].url
        val recordedCalls = mutableListOf<Pair<String, String>>()

        val fakeClient = object : BaseMainnetRpcClient() {
            override suspend fun callSingleEndpoint(
                endpointUrl: String,
                method: String,
                params: JSONArray
            ): RpcCallResult {
                recordedCalls += endpointUrl to method
                if (endpointUrl == primary) {
                    return RpcCallResult(
                        endpointUrl = endpointUrl,
                        rawResponse = """{"error":"Gateway timeout HTTP 504"}""",
                        jsonResult = null,
                        latencyMs = 42L,
                        httpCode = 504,
                        missReason = "Gateway timeout HTTP 504"
                    )
                }
                val resultHex = when (method) {
                    "eth_getBalance" -> "0xde0b6b3a7640000" // 1.0 ETH
                    "eth_getTransactionCount" -> "0x7" // 7
                    "eth_blockNumber" -> "0x14fb180" // 22_000_000
                    else -> "0x0"
                }
                val body = """{"jsonrpc":"2.0","id":1,"result":"$resultHex"}"""
                return RpcCallResult(
                    endpointUrl = endpointUrl,
                    rawResponse = body,
                    jsonResult = JSONObject(body),
                    latencyMs = 15L,
                    httpCode = 200,
                    missReason = null
                )
            }
        }

        // Invalid address fails immediately with zero RPC calls
        val invalidRes = fakeClient.fetchWalletSnapshot("not-an-evm-address")
        assertTrue(invalidRes.isFailure)
        assertTrue(recordedCalls.isEmpty())

        // Valid lowercase address fails over primary -> secondary and pins nonce + blockNumber to secondary
        val snap = fakeClient.fetchWalletSnapshot(TARGET_LOWER).getOrThrow()
        assertEquals(TARGET_CHECKSUM, snap.address)
        assertEquals(BigInteger("1000000000000000000"), snap.weiBalance)
        assertEquals(0, snap.ethBalance.compareTo(BigDecimal("1")))
        assertEquals(7L, snap.transactionCount)
        assertEquals(22_000_000L, snap.latestBlockNumber)
        assertEquals(secondary, snap.endpointUsed)
        assertEquals(AnikaConstants.BASE_CHAIN_ID, snap.chainId)

        assertEquals(
            listOf(
                primary to "eth_getBalance",
                secondary to "eth_getBalance",
                secondary to "eth_getTransactionCount",
                secondary to "eth_blockNumber"
            ),
            recordedCalls
        )
    }

    @Test
    fun rpcMetricsStore_assignsUniqueIdsUnderConcurrentWrites() {
        val threads = 6
        val perThread = 20
        val pool = Executors.newFixedThreadPool(threads)
        val latch = CountDownLatch(threads)
        val errors = CopyOnWriteArrayList<Throwable>()

        repeat(threads) { t ->
            pool.submit {
                try {
                    repeat(perThread) { i ->
                        BaseRpcMetricsStore.record(
                            endpointUrl = "https://mainnet.base.org",
                            method = "eth_getBalance",
                            httpCode = if (i % 5 == 0) 504 else 200,
                            latencyMs = (t * 10 + i).toLong()
                        )
                    }
                } catch (e: Throwable) {
                    errors += e
                } finally {
                    latch.countDown()
                }
            }
        }
        assertTrue(latch.await(10, TimeUnit.SECONDS))
        pool.shutdownNow()
        assertTrue("Unexpected concurrency errors: $errors", errors.isEmpty())
        assertEquals(threads * perThread, BaseRpcMetricsStore.totalRequests.value)
        val obs = BaseRpcMetricsStore.observations.value
        assertEquals(50, obs.size)
        assertEquals(obs.size, obs.map { it.id }.toSet().size)
    }

    @Test
    fun eip6963Probe_reportsConnectedReadyForCallbackAndUsesCoinbaseRdnsOnMismatch() {
        val matchProbe = CoinbaseEip6963Probe.probeDeviceEnvironment(
            context = context,
            uiActiveAccount = TARGET_CHECKSUM,
            coinbaseSessionAddress = TARGET_LOWER,
            nativeSignerAddress = null,
            baseRpcReachable = true,
            activeChainId = AnikaConstants.BASE_CHAIN_ID
        )
        assertEquals(CoinbaseConnectionStatus.CONNECTED_READY, matchProbe.coinbaseStatus)
        assertEquals(TARGET_CHECKSUM, matchProbe.sdkReportedAddress)
        assertEquals(AccountMatchStatus.MATCH, matchProbe.matchStatus)

        val mismatchProbe = CoinbaseEip6963Probe.probeDeviceEnvironment(
            context = context,
            uiActiveAccount = OTHER_CHECKSUM,
            coinbaseSessionAddress = TARGET_LOWER,
            nativeSignerAddress = null,
            baseRpcReachable = true,
            activeChainId = AnikaConstants.BASE_CHAIN_ID
        )
        assertEquals(AccountMatchStatus.MISMATCH, mismatchProbe.matchStatus)
        val mismatchEvent = mismatchProbe.emittedEvents.firstOrNull {
            it.eventType == Eip6963EventType.ADDRESS_MISMATCH
        }
        assertNotNull(mismatchEvent)
        assertEquals(CoinbaseEip6963Probe.COINBASE_RDNS, mismatchEvent?.providerRdns)
    }

    @Test
    fun sdkAccountMatcher_matchesCaseInsensitivelyAndDetectsMismatch() {
        assertEquals(
            AccountMatchStatus.MATCH,
            SdkAccountMatcher.evaluateAccountMatch(TARGET_CHECKSUM, TARGET_LOWER)
        )
        assertEquals(
            AccountMatchStatus.MISMATCH,
            SdkAccountMatcher.evaluateAccountMatch(TARGET_CHECKSUM, OTHER_CHECKSUM)
        )
        assertEquals(
            AccountMatchStatus.SDK_NOT_CONNECTED,
            SdkAccountMatcher.evaluateAccountMatch(TARGET_CHECKSUM, null)
        )
        assertEquals(
            AccountMatchStatus.INVALID_UI_ADDRESS,
            SdkAccountMatcher.evaluateAccountMatch("0xbad", TARGET_CHECKSUM)
        )
    }
}
