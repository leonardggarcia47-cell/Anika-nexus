package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.domain.AnikaConstants
import com.example.ui.AnikaUiState
import com.example.ui.screens.CloudAndOpsHubScreen
import com.example.ui.theme.AnikaNexusTheme
import com.example.util.AppPrivateAuditFileLogger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditFileLoggerAndLinksTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var logger: AppPrivateAuditFileLogger

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        logger = AppPrivateAuditFileLogger(context)
        logger.getLogFile().delete()
    }

    @After
    fun tearDown() {
        logger.getLogFile().delete()
    }

    @Test
    fun `sanitizeSecrets scrubs Google API keys, JWTs, Bearer tokens, and private keys`() {
        val raw = "key=AIzaSyD1234567890abcdefghij_klmnop " +
            "Authorization: Bearer abc123.token_xyz " +
            "jwt=eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NSJ9.signatureHere " +
            "private_key=0xdeadbeef1234567890"
        val cleaned = AppPrivateAuditFileLogger.sanitizeSecrets(raw)

        assertFalse(cleaned.contains("AIzaSyD1234567890"))
        assertFalse(cleaned.contains("abc123.token_xyz"))
        assertFalse(cleaned.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertFalse(cleaned.contains("0xdeadbeef1234567890"))
        assertTrue(cleaned.contains("[REDACTED_API_KEY]"))
        assertTrue(cleaned.contains("Bearer [REDACTED_TOKEN]"))
        assertTrue(cleaned.contains("[REDACTED_JWT]"))
        assertTrue(cleaned.contains("private_key=[REDACTED]"))
    }

    @Test
    fun `append writes to filesDir audit log and caps at 2000 lines`() {
        for (i in 1..2010) {
            logger.append(
                category = "SECURITY",
                action = "EVENT_$i",
                detail = "Audit check #$i with AIzaSyDummySecretKey123456789012345"
            )
        }

        assertEquals(AppPrivateAuditFileLogger.MAX_LINES, logger.lineCount())
        val exportText = logger.readAllForExport()
        assertFalse(exportText.contains("AIzaSyDummySecretKey123456789012345"))
        assertFalse(exportText.contains("EVENT_1 |"))
        assertTrue(exportText.contains("EVENT_11 |"))
        assertTrue(exportText.contains("EVENT_2010 |"))
        assertEquals(5, logger.readTailLines(limit = 5).size)
    }

    @Test
    fun `official Anika and Garcia Sounds external URLs match specification`() {
        assertEquals("https://suno.com/@anikainc", AnikaConstants.SUNO_ARTIST_URL)
        assertEquals("https://app.jumpstr.io/", AnikaConstants.JUMPSTR_APP_URL)
        assertEquals("https://open.spotify.com/artist/1ZAdSNKE0EHDi8Mi1rvlIu", AnikaConstants.SPOTIFY_ARTIST_URL)
    }

    @Test
    fun `cloud and ops hub renders official platform links and audit file controls`() {
        logger.append(category = "OPS", action = "BOOT", detail = "Engine ready")

        composeTestRule.setContent {
            AnikaNexusTheme {
                CloudAndOpsHubScreen(
                    uiState = AnikaUiState(),
                    auditLogs = emptyList(),
                    onFirebaseUserChanged = {},
                    onSyncAllToFirestore = {},
                    onClearAuditLogs = {},
                    onOpenGoogleBackendTools = {},
                    onOpenDiagnostics = {},
                    onOpenCrossProjectBridge = {},
                    onOpenAnikaTools = {},
                    onOpenInternalStorage = {},
                    onOpenPhoneSwitchboard = {},
                    onOpenFacebookStudio = {},
                    onOpenWorkbench = {}
                )
            }
        }

        val listNode = composeTestRule.onNodeWithTag("cloud_and_ops_hub_screen")
        listNode.performScrollToNode(hasTestTag("btn_link_suno"))
        composeTestRule.onNodeWithTag("btn_link_suno").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_link_jumpstr").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_link_spotify").assertIsDisplayed()

        listNode.performScrollToNode(hasTestTag("btn_copy_audit_file"))
        composeTestRule.onNodeWithTag("btn_copy_audit_file").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_share_audit_file").assertIsDisplayed()
    }
}
