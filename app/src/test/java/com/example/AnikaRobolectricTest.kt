package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AiChatMessageEntity
import com.example.data.local.AnikaDatabase
import com.example.data.local.AuditLogEntity
import com.example.data.local.SolidityContractEntity
import com.example.data.local.WorkspaceProjectEntity
import com.example.domain.AiStudioMode
import com.example.domain.AudioTargetChannels
import com.example.domain.AudioTargetSampleRate
import com.example.domain.BaseNetworkEnvironment
import com.example.domain.GarciaSoundsAudioEngine
import com.example.ui.AnikaUiState
import com.example.ui.screens.AiStudioAssistantScreen
import com.example.ui.screens.AiStudioUiState
import com.example.ui.screens.BaseDevWorkspaceScreen
import com.example.ui.screens.BaseDevWorkspaceUiState
import com.example.ui.screens.GarciaSoundsAudioScreen
import com.example.ui.screens.GarciaSoundsUiState
import com.example.ui.theme.AnikaNexusTheme
import com.example.util.AndroidAudioConverter
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AnikaRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AnikaDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AnikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        AndroidAudioConverter.getExportsDir(context).listFiles()?.forEach { it.delete() }
    }

    @Test
    fun `room v4 stores and retrieves ai chat, workspace projects, solidity drafts, and audit logs`() = runBlocking {
        db.aiChatMessageDao().insert(
            AiChatMessageEntity(
                modeId = AiStudioMode.DEV_ASSISTANT.id,
                modeLabel = AiStudioMode.DEV_ASSISTANT.label,
                role = "user",
                content = "Inspect Room v4 migration",
                modelUsed = "operator"
            )
        )
        val history = db.aiChatMessageDao().getAllChronological()
        assertEquals(1, history.size)
        assertEquals("Inspect Room v4 migration", history.first().content)

        val projId = db.workspaceProjectDao().insert(
            WorkspaceProjectEntity(
                name = "Garcia Sounds Master",
                moduleType = "Audio Engine",
                targetNetwork = "Local Device"
            )
        )
        assertTrue(projId > 0L)

        val contractId = db.solidityContractDao().insert(
            SolidityContractEntity(
                name = "GarciaSoundsIpRegistry",
                networkChainId = 84532L,
                sourceCode = "pragma solidity ^0.8.24; contract Test {}",
                abiJson = "[]"
            )
        )
        assertTrue(contractId > 0L)

        val auditId = db.auditLogDao().insert(
            AuditLogEntity(
                category = "SECURITY",
                action = "VERIFY",
                detail = "Verified Room v4 persistence",
                severity = "INFO"
            )
        )
        assertTrue(auditId > 0L)
    }

    @Test
    fun `android audio converter lists local wav exports builds fileprovider share intent and deletes file`() {
        val exportsDir = AndroidAudioConverter.getExportsDir(context)
        val pcmSamples = ShortArray(4410) { 1000 }
        val pcmBytes = GarciaSoundsAudioEngine.shortsToLittleEndianBytes(pcmSamples)
        val wavHeader = GarciaSoundsAudioEngine.buildWavHeader(
            pcmDataSizeBytes = pcmBytes.size,
            sampleRateHz = 44_100,
            channels = 1
        )
        val wavFile = File(exportsDir, "test_master_44k1_mono.wav")
        wavFile.outputStream().use { out ->
            out.write(wavHeader)
            out.write(pcmBytes)
        }

        val listed = AndroidAudioConverter.listLocalWavExports(context)
        assertEquals(1, listed.size)
        val item = listed.first()
        assertEquals("test_master_44k1_mono.wav", item.outputFileName)
        assertEquals(44_100, item.sampleRateHz)
        assertEquals(1, item.channels)
        assertEquals(16, item.bitsPerSample)
        assertTrue(item.sha256Hex.startsWith("0x"))

        val shareIntentRes = AndroidAudioConverter.buildShareWavIntent(context, item.absolutePath)
        assertTrue(shareIntentRes.isSuccess)
        val chooserIntent = shareIntentRes.getOrThrow()
        assertEquals(Intent.ACTION_CHOOSER, chooserIntent.action)
        val targetIntent = chooserIntent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertNotNull(targetIntent)
        assertEquals("audio/wav", targetIntent?.type)

        assertTrue(AndroidAudioConverter.deleteLocalWavExport(item.absolutePath))
        assertFalse(wavFile.exists())
        assertTrue(AndroidAudioConverter.listLocalWavExports(context).isEmpty())
    }

    @Test
    fun `garcia sounds screen renders local guarantee and updates sample rate and channel chips`() {
        var selectedRate: AudioTargetSampleRate? = null
        var selectedCh: AudioTargetChannels? = null

        composeTestRule.setContent {
            AnikaNexusTheme {
                GarciaSoundsAudioScreen(
                    state = GarciaSoundsUiState(),
                    onInspectAudioUri = {},
                    onSelectSampleRate = { selectedRate = it },
                    onSelectChannels = { selectedCh = it },
                    onStartConversion = {},
                    onCancelConversion = {},
                    onRefreshExports = {},
                    onExportToSafUri = { _, _ -> },
                    onDeleteExport = {},
                    onOpenSunoCatalog = {},
                    onOpenHdVideoStudio = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("garcia_sounds_audio_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("ZERO-UPLOAD AUDIO STUDIO GUARANTEE").assertIsDisplayed()
        composeTestRule.onNodeWithTag("garcia_sounds_audio_screen")
            .performScrollToNode(hasTestTag("chip_rate_48000"))
        composeTestRule.onNodeWithTag("chip_rate_48000")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("garcia_sounds_audio_screen")
            .performScrollToNode(hasTestTag("chip_ch_1"))
        composeTestRule.onNodeWithTag("chip_ch_1")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(AudioTargetSampleRate.RATE_48000, selectedRate)
        assertEquals(AudioTargetChannels.MONO, selectedCh)
    }

    @Test
    fun `ai studio screen switches modes and displays honest acceptance matrix`() {
        var selectedMode: AiStudioMode? = null

        composeTestRule.setContent {
            AnikaNexusTheme {
                AiStudioAssistantScreen(
                    uiState = AnikaUiState(),
                    aiStudioState = AiStudioUiState(),
                    chatMessages = emptyList(),
                    workspaceProjects = emptyList(),
                    activeNetworkLabel = "Sepolia 84532",
                    wavExportsCount = 0,
                    onSelectMode = { selectedMode = it },
                    onPromptChanged = {},
                    onSendPrompt = {},
                    onClearChatHistory = {},
                    onCreateProject = { _, _, _, _ -> },
                    onSelectProject = {},
                    onDeleteProject = {},
                    onOpenGarciaSounds = {},
                    onOpenBaseDev = {},
                    onOpenCloudOps = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Switch to Gemini Studio tab
        composeTestRule.onNodeWithTag("ai_studio_subtab_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chip_ai_mode_code_gen").performClick()
        composeTestRule.waitForIdle()
        assertEquals(AiStudioMode.CODE_GEN, selectedMode)

        // Switch to Services & Acceptance tab
        composeTestRule.onNodeWithTag("ai_studio_subtab_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("services_acceptance_tab").assertIsDisplayed()
        composeTestRule.onNodeWithText("SERVICE STATUS & ACCEPTANCE").assertIsDisplayed()
    }

    @Test
    fun `base dev workspace defaults to Sepolia 84532 and enforces approval checkbox on deploy tab`() {
        var switchedNet: BaseNetworkEnvironment? = null
        var preparedApproval: Boolean? = null

        composeTestRule.setContent {
            AnikaNexusTheme {
                BaseDevWorkspaceScreen(
                    uiState = AnikaUiState(),
                    devState = BaseDevWorkspaceUiState(),
                    savedContracts = emptyList(),
                    onSelectNetwork = { switchedNet = it },
                    onRefreshNetworkStatus = {},
                    onInspectContractAddressChanged = {},
                    onInspectContract = {},
                    onReadCallChanged = { _, _, _ -> },
                    onRunReadOnlyCall = {},
                    onLoadTemplate = {},
                    onEditorChanged = { _, _, _ -> },
                    onSaveContractDraft = {},
                    onLoadSavedContract = {},
                    onDeleteSavedContract = {},
                    onBytecodeChanged = {},
                    onPrepareDeploymentPlan = { preparedApproval = it },
                    onExecuteApprovedDeployment = {},
                    onOpenWalletScreen = {},
                    onOpenVerifierScreen = {},
                    onOpenWeb3Tools = {},
                    onOpenChainSync = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("chip_network_84532").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chip_network_8453").performClick()
        composeTestRule.waitForIdle()
        assertEquals(BaseNetworkEnvironment.BASE_MAINNET, switchedNet)

        // Switch to Deploy & Tx History tab
        composeTestRule.onNodeWithTag("base_dev_subtab_3").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_prepare_deploy_plan").performClick()
        composeTestRule.waitForIdle()
        assertEquals(false, preparedApproval)

        composeTestRule.onNodeWithTag("checkbox_human_deploy_approval").performClick()
        composeTestRule.onNodeWithTag("btn_prepare_deploy_plan").performClick()
        composeTestRule.waitForIdle()
        assertEquals(true, preparedApproval)
    }
}
