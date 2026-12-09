package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.audio.LiveAudioDspUtils
import com.example.audio.LiveSongPlaybackEngine
import com.example.audio.PlaybackSourceMode
import com.example.data.local.AssetEntity
import com.example.domain.AnikaConstants
import com.example.domain.AnikaIpLiquidatorConnectorEngine
import com.example.domain.FounderSovereignPresets
import com.example.domain.LoanCurrency
import com.example.domain.NexusStellarVaultAndLovableEngine
import com.example.domain.SunoCatalog
import com.example.domain.SunoCatalogBulkImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NexusStellarVaultAndLivePlaybackTest {

    @Test
    fun stellarVaultPatternValidatorMatchesOnlyFullValid42CharPrefixSuffix() {
        assertEquals("NEXUS STELLAR VAULT", AnikaConstants.NEXUS_STELLAR_VAULT_NAME)
        assertEquals("0x47d8bd…176590", AnikaConstants.NEXUS_STELLAR_VAULT_DISPLAY_ID)

        // Truncated display ID must NOT pass as a valid 42-char EVM contract
        assertFalse(AnikaIpLiquidatorConnectorEngine.isValidEvmAddress(AnikaConstants.NEXUS_STELLAR_VAULT_DISPLAY_ID))
        assertFalse(NexusStellarVaultAndLovableEngine.matchesStellarVaultDisplayPattern(AnikaConstants.NEXUS_STELLAR_VAULT_DISPLAY_ID))

        val validFull = "0x47d8bd0000000000000000000000000000176590"
        assertTrue(NexusStellarVaultAndLovableEngine.matchesStellarVaultDisplayPattern(validFull))
        assertFalse(NexusStellarVaultAndLovableEngine.matchesStellarVaultDisplayPattern(AnikaConstants.GARCIA_CONTRACT_ADDRESS))
    }

    @Test
    fun syncAllAssetsAndSongsCoversFounderAssetsAndAll44SunoTracksWithoutDuplicatesOrForgedReceipts() {
        val founderAssets = FounderSovereignPresets.buildPresetAssets().mapIndexed { idx, a ->
            a.copy(id = (idx + 1).toLong())
        }
        val sunoBatch = SunoCatalogBulkImporter.preparePublicSunoBatch(existingAssets = founderAssets)
        val sunoAssets = sunoBatch.importedEntities.mapIndexed { idx, a ->
            a.copy(id = (founderAssets.size + idx + 1).toLong())
        }
        val allAssets = founderAssets + sunoAssets
        assertEquals(founderAssets.size + 44, allAssets.size)

        val firstPlan = NexusStellarVaultAndLovableEngine.planFullSyncToVaultAndTransactions(
            assets = allAssets,
            existingPositions = emptyList(),
            existingTransactions = emptyList(),
            ownerWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            targetContractAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS,
            currency = LoanCurrency.USDC
        )

        assertEquals(allAssets.size, firstPlan.mergedPositions.size)
        assertEquals(allAssets.size, firstPlan.newlyVaultedCount)
        assertEquals(0, firstPlan.unlockedExistingCount)
        assertTrue(firstPlan.mergedPositions.none { it.isLocked })
        assertEquals(allAssets.size, firstPlan.missingTransactionRows.size)
        assertTrue(firstPlan.totalMusicAssets >= 44)
        // Must NEVER mark unconfirmed/un-hashed rows as CONFIRMED
        assertTrue(firstPlan.missingTransactionRows.none { it.status == "CONFIRMED" && it.receiptBlock == null })

        // Draw debt on one position and simulate a legacy off-chain VAULT LOCK; re-run sync:
        // lock must clear to UNLOCKED/AVAILABLE while debt, valuation & zero duplicate txs are preserved
        val withLoan = firstPlan.mergedPositions.toMutableList()
        withLoan[0] = AnikaIpLiquidatorConnectorEngine.drawLoan(withLoan[0], 100.0).getOrThrow()
            .copy(isLocked = true)

        val secondPlan = NexusStellarVaultAndLovableEngine.planFullSyncToVaultAndTransactions(
            assets = allAssets,
            existingPositions = withLoan,
            existingTransactions = firstPlan.missingTransactionRows,
            ownerWallet = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            targetContractAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS
        )

        assertEquals(0, secondPlan.newlyVaultedCount)
        assertEquals(1, secondPlan.unlockedExistingCount)
        assertEquals(allAssets.size, secondPlan.preservedPositionCount)
        assertTrue(secondPlan.mergedPositions.none { it.isLocked })
        assertEquals(0, secondPlan.missingTransactionRows.size)
        assertEquals(allAssets.size, secondPlan.skippedExistingTransactionCount)
        assertEquals(100.0, secondPlan.mergedPositions[0].loanDrawnUsd, 0.01)

        // Start Fresh Vault archive captures summary cleanly for unlocked/active positions
        val archive = NexusStellarVaultAndLovableEngine.buildSessionArchive(
            sessionNumber = 1,
            positions = secondPlan.mergedPositions,
            boundFullContractAddress = AnikaConstants.GARCIA_CONTRACT_ADDRESS
        )
        assertEquals(1, archive.sessionNumber)
        assertEquals(allAssets.size, archive.archivedPositionCount)
        assertEquals(100.0, archive.archivedDebtUsd, 0.01)
    }

    @Test
    fun lovableSyncPayloadAndResponseParsingRedactSecretsAndExtractValidContract() {
        val sampleAsset = AssetEntity(
            id = 1L,
            title = "No future without me (@anikainc) [suno_04]",
            category = "Music Master IP",
            valuationUsd = 500.0,
            tokenSymbol = "GS04",
            tokenSupply = 1.0,
            tokenUnitPriceUsd = 500.0,
            tokenValueUsd = 500.0,
            sha256Digest = "0xabc",
            assetId = AnikaIpLiquidatorConnectorEngine.computeRecordId("suno", "suno_04", "No future without me")
        )
        val payload = NexusStellarVaultAndLovableEngine.buildLovableSyncArgumentsJson(
            vaultSessionNumber = 2,
            boundVaultContractAddress = "0x47d8bd0000000000000000000000000000176590",
            activeWalletAddress = AnikaConstants.FOUNDER_WALLET_ADDRESS,
            assets = listOf(sampleAsset),
            positions = emptyList(),
            trackedTransactions = emptyList(),
            livePlayCounts = mapOf("suno_04" to 211)
        )
        assertTrue(payload.contains("NEXUS STELLAR VAULT"))
        assertTrue(payload.contains("0x47d8bd…176590"))
        assertTrue(payload.contains("211"))

        val parsedValid = NexusStellarVaultAndLovableEngine.parseLovableSyncResponse(
            """{"vaultContractAddress":"0x47d8bd0000000000000000000000000000176590","status":"ok"}"""
        )
        assertTrue(parsedValid.connected)
        assertEquals("0x47d8bd0000000000000000000000000000176590", parsedValid.discoveredContractAddress)

        val parsedInvalid = NexusStellarVaultAndLovableEngine.parseLovableSyncResponse(
            """{"vaultContractAddress":"0x47d8bd…176590"}"""
        )
        assertNull(parsedInvalid.discoveredContractAddress)
    }

    @Test
    fun liveSongPlaybackEngineSynthAndLivePlayCountsTrackInAppPlays() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val track = SunoCatalog.tracks.first()
        val initialPlays = track.plays

        assertEquals(213, LiveAudioDspUtils.parseDurationSeconds("3:33"))
        assertEquals("3:33", LiveAudioDspUtils.formatSecondsClock(213))

        val profile = LiveAudioDspUtils.buildTrackProfile(track)
        val pcm = LiveAudioDspUtils.renderPcmBlock(profile, 512, 0L)
        assertEquals(512, pcm.size)
        assertTrue(pcm.any { it.toInt() != 0 })

        val engine = LiveSongPlaybackEngine(context)
        engine.playOrToggleTrack(track, headlessSimulation = true)

        val playingState = engine.playbackState.value
        assertEquals(track.id, playingState.trackId)
        assertTrue(playingState.isPlaying)
        assertFalse(playingState.isPaused)
        assertEquals(PlaybackSourceMode.LIVE_SYNTH_432_HZ, playingState.sourceMode)
        assertEquals(initialPlays + 1, engine.livePlayCounts.value[track.id])

        // Toggle same track -> pauses without resetting count
        engine.playOrToggleTrack(track, headlessSimulation = true)
        assertFalse(engine.playbackState.value.isPlaying)
        assertTrue(engine.playbackState.value.isPaused)
        assertEquals(initialPlays + 1, engine.livePlayCounts.value[track.id])

        // Resume -> increments or stays active? Resume keeps active play without double counting pause->resume
        engine.playOrToggleTrack(track, headlessSimulation = true)
        assertTrue(engine.playbackState.value.isPlaying)
        assertEquals(initialPlays + 1, engine.livePlayCounts.value[track.id])

        // Stop clears active state
        engine.stop()
        assertNull(engine.playbackState.value.trackId)
        assertFalse(engine.playbackState.value.isPlaying)
        assertNotNull(engine.livePlayCounts.value[track.id])
    }
}
