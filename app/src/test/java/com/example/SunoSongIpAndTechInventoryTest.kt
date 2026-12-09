package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.local.AssetEntity
import com.example.domain.ParsedExternalSunoTrack
import com.example.domain.SunoCatalog
import com.example.domain.SunoCatalogBulkImporter
import com.example.domain.SunoIpInventoryExporters
import com.example.domain.SunoSongIpAndTechEngine
import com.example.domain.TechScope
import com.example.domain.UniversalAssetReconciliationEngine
import com.example.domain.UniversalAssetSource
import com.example.network.SunoProfileHttpFetcher
import com.example.ui.SunoIpTechUiActions
import com.example.ui.components.SunoSongIpAndTechSectionHost
import com.example.util.NexusSunoIpInventoryCodec
import com.example.util.SunoIpInventorySnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SunoSongIpAndTechInventoryTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun frostBiteAndCatalogReconcileIndividuallyWithBidirectionalTechLinks() {
        val roomAssets = listOf(
            AssetEntity(
                id = 10L,
                title = "feazer burn (@anikainc) [suno_10]",
                category = SunoCatalogBulkImporter.DEFAULT_CATEGORY,
                valuationUsd = 250.0,
                tokenSymbol = "GS0010",
                tokenSupply = 1.0,
                tokenUnitPriceUsd = 250.0,
                tokenValueUsd = 250.0,
                sha256Digest = "0x" + "ab".repeat(32),
                isAnchored = true,
                assetId = com.example.domain.AnikaIpLiquidatorConnectorEngine.computeRecordId("suno", "suno_10", "feazer burn"),
                onChainTxHash = "0x" + "11".repeat(32)
            )
        )

        val (songs, techs) = SunoSongIpAndTechEngine.initializeOrReconcileInventory(
            existingSongs = emptyList(),
            existingTechs = emptyList(),
            sunoTracks = SunoCatalog.tracks,
            roomAssets = roomAssets
        )

        // One song = one individual IP record (all 44 baseline songs preserved individually)
        assertEquals(SunoCatalog.tracks.size, songs.size)
        assertEquals(44, songs.size)

        // Verify FROST BITE exact official title & metadata (not renamed to prior draft "feazer burn")
        val frostBite = songs.first { it.ipAssetId == SunoSongIpAndTechEngine.FROST_BITE_IP_ID }
        assertEquals("FROST BITE", frostBite.officialTitle)
        assertEquals("Leonard", frostBite.artistCreator)
        assertEquals("https://suno.com/s/CiycroUUjx6J93qm", frostBite.sourceUrl)
        assertEquals("CiycroUUjx6J93qm", frostBite.sunoTrackId)
        assertEquals("suno_10", frostBite.existingSunoCatalogId)
        assertEquals(listOf("feazer burn"), frostBite.priorDraftAliases)
        assertEquals(152, frostBite.bpm)
        assertEquals("Drill", frostBite.genre)
        assertEquals("Approximately 4:05", frostBite.runtime)
        assertTrue(frostBite.productionDetails.contains("Icy piano", ignoreCase = true))
        assertTrue(frostBite.productionDetails.contains("sliding 808s", ignoreCase = true))
        assertTrue(frostBite.productionDetails.contains("gunshot-style hi-hats", ignoreCase = true))
        assertTrue(frostBite.productionDetails.contains("violin sting", ignoreCase = true))
        assertEquals(10L, frostBite.linkedRoomAssetId)

        // Missing unretrieved fields remain Pending rather than invented
        assertEquals("", frostBite.lyrics)
        assertNull(frostBite.viewsCount)
        assertTrue("Lyrics" in frostBite.missingFieldsList())
        assertTrue("Publication Date" in frostBite.missingFieldsList())

        // Verify song-specific technology FB-TECH-001
        val fbTech = techs.first { it.techId == "FB-TECH-001" }
        assertEquals("AI-assisted music creation workflow", fbTech.name)
        assertEquals("Production workflow", fbTech.classification)
        assertEquals(TechScope.SONG_SPECIFIC, fbTech.scope)
        assertFalse(fbTech.reusable)
        assertEquals(listOf(frostBite.ipAssetId), fbTech.linkedSongIds)
        assertTrue("FB-TECH-001" in frostBite.linkedTechIds)

        // Verify Shared ANIKA technologies are single master records linked to multiple songs
        val importerTech = techs.first { it.techId == SunoSongIpAndTechEngine.TECH_IMPORTER_ID }
        assertEquals(TechScope.SHARED_ANIKA, importerTech.scope)
        assertTrue(importerTech.reusable)
        assertEquals(44, importerTech.linkedSongIds.size)

        val dualTuningTech = techs.first { it.techId == SunoSongIpAndTechEngine.TECH_DUAL_TUNING_ID }
        assertEquals(2, dualTuningTech.linkedSongIds.size)
        assertTrue(frostBite.ipAssetId in dualTuningTech.linkedSongIds)

        // Verify UniversalAssetReconciliationEngine uses official FROST BITE title when given songIpRecords
        val (reconciled, _) = UniversalAssetReconciliationEngine.reconcileAllSources(
            roomAssets = roomAssets,
            portfolioAssets = emptyList(),
            cdpDeployments = emptyList(),
            sunoTracks = SunoCatalog.tracks,
            songIpRecords = songs
        )
        val reconciledFrostBite = reconciled.first {
            it.source == UniversalAssetSource.SUNO_MUSIC && it.sourceRecordRef == "CiycroUUjx6J93qm"
        }
        assertEquals("FROST BITE", reconciledFrostBite.title)
        assertEquals(frostBite.universalAssetId, reconciledFrostBite.universalAssetId)

        // Verify integrity check reports zero duplicates and zero orphan links
        val integrity = SunoSongIpAndTechEngine.analyzeIntegrity(songs, techs)
        assertEquals(0, integrity.potentialDuplicates.size)
        assertEquals(0, integrity.orphanTechLinks.size)
        assertEquals(0, integrity.unlinkedSongs.size)
        assertEquals(1, integrity.songSpecificTechCount)
        assertEquals(8, integrity.sharedAnikaTechCount)
    }

    @Test
    fun mergeExternalTracksEnrichesMissingFieldsWithoutOverwritingOfficialTitleOrCreatingDuplicates() {
        val (baseSongs, baseTechs) = SunoSongIpAndTechEngine.initializeOrReconcileInventory(
            existingSongs = emptyList(),
            existingTechs = emptyList()
        )
        val incoming = listOf(
            ParsedExternalSunoTrack(
                sunoTrackId = "CiycroUUjx6J93qm",
                sourceUrl = "https://suno.com/s/CiycroUUjx6J93qm",
                title = "Frost Bite (Renamed Test Attempt)",
                artist = "Leonard",
                lyrics = "[Verse 1]\nVerified supplied lyrics line",
                publishedDateIso = "2026-12-01"
            ),
            ParsedExternalSunoTrack(
                sunoTrackId = "new_track_999",
                sourceUrl = "https://suno.com/s/new_track_999",
                title = "Pacific Pearl Anthem",
                artist = "@anikainc",
                bpm = 138,
                genre = "Trap",
                runtime = "3:22"
            )
        )

        val (mergedSongs, _, run) = SunoSongIpAndTechEngine.mergeExternalTracks(baseSongs, baseTechs, incoming)
        assertEquals(45, mergedSongs.size)
        assertEquals(1, run.tracksImported)
        assertEquals(1, run.tracksEnriched)

        val frostBiteAfter = mergedSongs.first { it.ipAssetId == SunoSongIpAndTechEngine.FROST_BITE_IP_ID }
        // Official title preserved
        assertEquals("FROST BITE", frostBiteAfter.officialTitle)
        // Missing fields filled & version incremented
        assertEquals("[Verse 1]\nVerified supplied lyrics line", frostBiteAfter.lyrics)
        assertEquals("2026-12-01", frostBiteAfter.publicationDateIso)
        assertEquals(2, frostBiteAfter.versionNumber)
        assertEquals(2, frostBiteAfter.versionHistory.size)

        // Repeating the same payload skips duplicates instead of creating double songs
        val (afterRepeat, _, repeatRun) = SunoSongIpAndTechEngine.mergeExternalTracks(mergedSongs, baseTechs, incoming)
        assertEquals(45, afterRepeat.size)
        assertEquals(2, repeatRun.duplicatesSkipped)
    }

    @Test
    fun searchFilterExportHtmlParserAndSealedCodecWorkEndToEnd() {
        val (songs, techs) = SunoSongIpAndTechEngine.initializeOrReconcileInventory(emptyList(), emptyList())

        // Search by BPM, Genre, Title, Artist, Suno ID
        assertTrue(SunoSongIpAndTechEngine.filterSongs(songs, "152").any { it.ipAssetId == SunoSongIpAndTechEngine.FROST_BITE_IP_ID })
        assertTrue(SunoSongIpAndTechEngine.filterSongs(songs, "Drill").any { it.ipAssetId == SunoSongIpAndTechEngine.FROST_BITE_IP_ID })
        assertTrue(SunoSongIpAndTechEngine.filterSongs(songs, "CiycroUUjx6J93qm").size == 1)
        assertTrue(SunoSongIpAndTechEngine.filterSongs(songs, "FROST BITE").size == 1)
        assertTrue(SunoSongIpAndTechEngine.filterSongs(songs, "Leonard").any { it.officialTitle == "FROST BITE" })

        assertEquals(1, SunoSongIpAndTechEngine.filterTechnologies(techs, TechScope.SONG_SPECIFIC).size)
        assertEquals(8, SunoSongIpAndTechEngine.filterTechnologies(techs, TechScope.SHARED_ANIKA).size)

        // Exporters preserve Pending labels and FB-TECH-001
        val songJson = SunoIpInventoryExporters.exportSongInventoryJson(songs)
        val techJson = SunoIpInventoryExporters.exportTechnologyInventoryJson(techs)
        val songCsv = SunoIpInventoryExporters.exportSongInventoryCsv(songs)
        assertTrue(songJson.contains("FROST BITE"))
        assertTrue(songJson.contains("\"Pending\""))
        assertTrue(techJson.contains("FB-TECH-001"))
        assertTrue(songCsv.contains("CiycroUUjx6J93qm"))

        // HTML parser handles genuine SSR OpenGraph + Next.js __NEXT_DATA__
        val ogHtml = """
            <html><head>
              <meta property="og:title" content="FROST BITE | Suno" />
              <meta property="og:description" content="152 BPM Drill" />
              <meta property="og:image" content="https://cdn2.suno.ai/frost.jpeg" />
            </head></html>
        """.trimIndent()
        val parsedOg = SunoProfileHttpFetcher.parseSunoHtmlDocument(ogHtml, "https://suno.com/s/CiycroUUjx6J93qm")
        assertEquals(1, parsedOg.size)
        assertEquals("FROST BITE", parsedOg.first().title)
        assertEquals("https://cdn2.suno.ai/frost.jpeg", parsedOg.first().artworkUrl)

        // Sealed codec round-trip
        val sealed = NexusSunoIpInventoryCodec.encodeSealedJson(SunoIpInventorySnapshot(songs = songs, technologies = techs))
        val decoded = NexusSunoIpInventoryCodec.decodeAndVerifySealedJson(sealed).getOrThrow()
        assertEquals(songs.size, decoded.songs.size)
        assertEquals(techs.size, decoded.technologies.size)
        assertEquals("FROST BITE", decoded.songs.first { it.ipAssetId == SunoSongIpAndTechEngine.FROST_BITE_IP_ID }.officialTitle)
    }

    @Test
    fun composePanelRendersFrostBiteAndSwitchesToTechInventoryShowingFbTech001() {
        val (songs, techs) = SunoSongIpAndTechEngine.initializeOrReconcileInventory(emptyList(), emptyList())
        composeRule.setContent {
            MaterialTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    SunoSongIpAndTechSectionHost(
                        songs = songs,
                        technologies = techs,
                        importRuns = emptyList(),
                        integrityReport = SunoSongIpAndTechEngine.analyzeIntegrity(songs, techs),
                        isLiveFetching = false,
                        statusMessage = null,
                        errorMessage = null,
                        actions = SunoIpTechUiActions(),
                        onSaveReportToDrive = { _, _, _ -> }
                    )
                }
            }
        }

        // Verify search by Suno ID brings FROST BITE directly and card displays
        composeRule.onNodeWithTag("input_suno_ip_song_search").performScrollTo().performTextInput("CiycroUUjx6J93qm")
        composeRule.onNodeWithTag("card_song_ip_${SunoSongIpAndTechEngine.FROST_BITE_IP_ID}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("FROST BITE").performScrollTo().assertIsDisplayed()

        // Scroll outer verticalScroll back up to header before interacting with horizontalScroll subtab Row
        composeRule.onNodeWithTag("btn_suno_ip_sync_profile").performScrollTo()
        composeRule.onNodeWithTag("chip_suno_ip_subtab_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("card_tech_FB-TECH-001").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("FB-TECH-001 — AI-assisted music creation workflow").performScrollTo().assertIsDisplayed()
    }
}
