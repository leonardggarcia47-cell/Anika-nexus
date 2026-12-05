package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AnikaDatabase
import com.example.data.local.AppBuilderRepository
import com.example.data.local.ExternalAppRegistryEntity
import com.example.domain.AppIntelligenceEngine
import com.example.domain.ApprovalActionType
import com.example.domain.ApprovalDecisionStatus
import com.example.domain.BridgeWorkflowPath
import com.example.domain.BuilderPlatformOrigin
import com.example.domain.ConnectorAuthState
import com.example.domain.ConnectorStatusSnapshot
import com.example.domain.MuseCapabilityStatus
import com.example.domain.RepoInspectionPayload
import com.example.network.GitHubSyncAdapter
import com.example.util.AppBuilderCredentialVault
import com.example.util.AppBuilderSecurityGuard
import com.example.util.CredentialProviderKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppBuilderConnectivityTest {

    private lateinit var context: Context
    private lateinit var db: AnikaDatabase
    private lateinit var repository: AppBuilderRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AnikaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = AppBuilderRepository(
            registryDao = db.externalAppRegistryDao(),
            syncLogDao = db.externalAppSyncLogDao(),
            approvalDao = db.externalAppApprovalDao(),
            museTaskDao = db.museTaskDao(),
            auditLogDao = db.auditLogDao()
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun testHttpsUrlValidationBlocksUnsafeTargets() {
        assertTrue(AppBuilderSecurityGuard.validateHttpsUrl("https://api.github.com/user").isSuccess)
        assertTrue(AppBuilderSecurityGuard.validateHttpsUrl("https://my-app.lovable.app").isSuccess)
        assertTrue(AppBuilderSecurityGuard.validateHttpsUrl("https://anika-api.replit.app/health").isSuccess)

        // Block cleartext HTTP, schemes, credentials in URL, loopback, private & metadata ranges
        assertTrue(AppBuilderSecurityGuard.validateHttpsUrl("http://api.github.com").isFailure)
        assertTrue(AppBuilderSecurityGuard.validateHttpsUrl("javascript:alert(1)").isFailure)
        assertTrue(AppBuilderSecurityGuard.validateHttpsUrl("file:///etc/passwd").isFailure)
        assertTrue(AppBuilderSecurityGuard.validateHttpsUrl("https://user:pass@github.com/org/repo").isFailure)
        assertTrue(AppBuilderSecurityGuard.validateHttpsUrl("https://localhost:8080/mcp").isFailure)
        assertTrue(AppBuilderSecurityGuard.validateHttpsUrl("https://127.0.0.1/admin").isFailure)
        assertTrue(AppBuilderSecurityGuard.validateHttpsUrl("https://169.254.169.254/latest/meta-data").isFailure)
        assertTrue(AppBuilderSecurityGuard.validateHttpsUrl("https://10.0.0.12/internal").isFailure)
        assertTrue(AppBuilderSecurityGuard.validateHttpsUrl("https://192.168.1.50/mcp").isFailure)
        assertTrue(AppBuilderSecurityGuard.validateHttpsUrl("https://172.16.4.2/mcp").isFailure)
        assertTrue(AppBuilderSecurityGuard.validateHttpsUrl("https://metadata.google.internal/computeMetadata").isFailure)
    }

    @Test
    fun testSecretRedactionStripsTokensAndKeys() {
        val raw = "Using github_pat_11ABCDEF1234567890_SECRET and ghp_abcdefghijklmnopqrstuvwxyz1234 " +
            "and glpat-abc123456789xyz and sk-live-supersecret9876543210 " +
            "and Bearer my.secret.token123 and password=topsecretvalue"
        val cleaned = AppBuilderSecurityGuard.redactSecrets(raw)

        assertFalse(cleaned.contains("11ABCDEF1234567890_SECRET"))
        assertFalse(cleaned.contains("ghp_abcdefghijklmnopqrstuvwxyz1234"))
        assertFalse(cleaned.contains("glpat-abc123456789xyz"))
        assertFalse(cleaned.contains("supersecret9876543210"))
        assertFalse(cleaned.contains("my.secret.token123"))
        assertFalse(cleaned.contains("topsecretvalue"))
        assertTrue(cleaned.contains("[REDACTED_GITHUB_PAT]"))
        assertTrue(cleaned.contains("[REDACTED_GITHUB_TOKEN]"))
        assertTrue(cleaned.contains("[REDACTED_GITLAB_TOKEN]"))
    }

    @Test
    fun testBranchProtectionAndIsolatedBranchNaming() {
        assertTrue(AppBuilderSecurityGuard.isProtectedBranch("main"))
        assertTrue(AppBuilderSecurityGuard.isProtectedBranch("MASTER"))
        assertTrue(AppBuilderSecurityGuard.isProtectedBranch("production"))
        assertTrue(AppBuilderSecurityGuard.isProtectedBranch("release/v2.0"))
        assertFalse(AppBuilderSecurityGuard.isProtectedBranch("muse/v91-auth-fix"))

        val branch = AppBuilderSecurityGuard.buildIsolatedBranchName("Auth Hardening & Tests!", 1764940000000L)
        assertTrue(branch.startsWith("muse/v91-auth-hardening-tests-"))
        assertFalse(AppBuilderSecurityGuard.isProtectedBranch(branch))
    }

    @Test
    fun testGitHubUrlParser() {
        assertEquals("leonardggarcia47-cell" to "Anika-inc", GitHubSyncAdapter.parseOwnerAndRepo("https://github.com/leonardggarcia47-cell/Anika-inc"))
        assertEquals("octocat" to "hello-world", GitHubSyncAdapter.parseOwnerAndRepo("https://github.com/octocat/hello-world.git"))
        assertEquals("anika" to "studio-web", GitHubSyncAdapter.parseOwnerAndRepo("anika/studio-web"))
        assertNull(GitHubSyncAdapter.parseOwnerAndRepo("not-a-valid-repo"))
        assertNull(GitHubSyncAdapter.parseOwnerAndRepo("https://github.com/onlyowner"))
    }

    @Test
    fun testDotReplitMetadataParser() {
        val sample = """
            run = "npm run dev"
            entrypoint = "src/index.ts"
            modules = ["nodejs-20", "postgresql-16"]

            [deployment]
            deploymentTarget = "autoscale"
            build = "npm run build"
            run = "npm run start"

            [[ports]]
            localPort = 3000
            externalPort = 80
        """.trimIndent()

        val meta = AppIntelligenceEngine.parseDotReplitMetadata(sample)
        assertEquals("npm run dev", meta.runCommand)
        assertEquals("src/index.ts", meta.entrypoint)
        assertEquals(listOf("nodejs-20", "postgresql-16"), meta.modules)
        assertEquals("autoscale", meta.deploymentTarget)
        assertTrue(meta.exposedPorts.contains("localport=3000"))
    }

    @Test
    fun testIntelligenceDetectsLovableProjectAndSecurityFindings() {
        val pkg = """
            {
              "name": "anika-lovable-portal",
              "dependencies": {
                "react": "^18.3.1",
                "@supabase/supabase-js": "^2.45.0",
                "tailwindcss": "^3.4.0",
                "stripe": "*"
              },
              "devDependencies": {
                "vite": "^5.4.0",
                "lovable-tagger": "^1.0.9"
              }
            }
        """.trimIndent()

        val payload = RepoInspectionPayload(
            fullName = "anika/anika-lovable-portal",
            owner = "anika",
            repoName = "anika-lovable-portal",
            repositoryUrl = "https://github.com/anika/anika-lovable-portal",
            defaultBranch = "main",
            latestCommitSha = "abc1234def56",
            latestCommitMessage = "feat: add checkout edge function",
            primaryLanguage = "TypeScript",
            homepageUrl = "https://anika-portal.lovable.app",
            isPrivate = true,
            permissionsSummary = "admin,push,pull",
            buildStatus = "COMPLETED (SUCCESS)",
            deploymentStatus = "PRODUCTION:SUCCESS",
            deploymentUrl = "https://anika-portal.lovable.app",
            filePaths = listOf(
                "package.json",
                "package-lock.json",
                "components.json",
                ".env",
                "supabase/config.toml",
                "supabase/functions/create-invoice/index.ts",
                "src/App.test.tsx"
            ),
            keyFilesContent = mapOf(
                "package.json" to pkg,
                "supabase/migrations/001.sql" to "CREATE TABLE IF NOT EXISTS invoices (id uuid primary key);"
            ),
            sampleSourceFiles = emptyList()
        )

        val report = AppIntelligenceEngine.analyzeRepository(payload)
        assertEquals(BuilderPlatformOrigin.LOVABLE, report.detectedOrigin)
        assertEquals("React + Vite + shadcn/ui", report.frontendFramework)
        assertEquals("Supabase Edge Functions (Deno)", report.backendFramework)
        assertTrue(report.databaseTechnology.contains("Supabase PostgreSQL"))
        assertEquals("Supabase Auth", report.authProvider)
        assertEquals("Lovable Cloud", report.deploymentProvider)
        assertTrue(report.detectedApiEndpoints.contains("EDGE /functions/v1/create-invoice"))
        assertTrue(report.detectedDbTables.contains("invoices"))
        assertTrue(report.detectedIntegrations.contains("Stripe"))
        assertEquals("ACTION_REQUIRED", report.securityStatus) // .env committed
        assertTrue(report.securityFindings.any { it.ruleId == "SEC-ENV-01" })
        assertTrue(report.securityFindings.any { it.ruleId == "DEP-PIN-01" }) // stripe: *
        assertEquals("CI_PASSING", report.testStatus)
        assertTrue(report.backendCompletenessScore >= 85)
    }

    @Test
    fun testIntelligenceDetectsReplitAndDuplicates() {
        val replitPayload = RepoInspectionPayload(
            fullName = "anika/garcia-sound-agent",
            owner = "anika",
            repoName = "garcia-sound-agent",
            repositoryUrl = "https://github.com/anika/garcia-sound-agent",
            defaultBranch = "main",
            latestCommitSha = "999aaa888bbb",
            latestCommitMessage = "init replit runtime",
            primaryLanguage = "Python",
            homepageUrl = "https://garcia-sound-agent.replit.app",
            isPrivate = false,
            permissionsSummary = "public-read",
            buildStatus = "NO_CI_RUNS",
            deploymentStatus = "NOT_REPORTED",
            deploymentUrl = "https://garcia-sound-agent.replit.app",
            filePaths = listOf(".replit", "replit.nix", "requirements.txt", "main.py"),
            keyFilesContent = mapOf(
                ".replit" to "run = \"uvicorn main:app\"\n[deployment]\ndeploymentTarget = \"cloudrun\"",
                "requirements.txt" to "fastapi==0.115.0\npsycopg2-binary==2.9.9"
            ),
            sampleSourceFiles = emptyList()
        )
        val report = AppIntelligenceEngine.analyzeRepository(replitPayload)
        assertEquals(BuilderPlatformOrigin.REPLIT, report.detectedOrigin)
        assertEquals("Python FastAPI", report.backendFramework)
        assertNotNull(report.dotReplitMetadata)
        assertEquals("cloudrun", report.dotReplitMetadata?.deploymentTarget)

        val appA = ExternalAppRegistryEntity(
            applicationId = "a1",
            applicationName = "Garcia Sound Portal",
            platformOrigin = "LOVABLE",
            repositoryUrl = "https://github.com/anika/garcia-sound-portal",
            lastSyncedCommit = "deadbeef1234"
        )
        val appB = ExternalAppRegistryEntity(
            applicationId = "b2",
            applicationName = "Garcia Sound Portal",
            platformOrigin = "REPLIT",
            repositoryUrl = "https://github.com/anika/garcia-sound-portal.git",
            lastSyncedCommit = "deadbeef1234"
        )
        val dups = AppIntelligenceEngine.detectDuplicateApps(listOf(appA, appB))
        assertEquals(1, dups.size)
        assertEquals(100, dups[0].similarityScorePct)
    }

    @Test
    fun testAcceptanceMatrixNeverFalselyMarksReplitConnected() {
        val lovable = ConnectorStatusSnapshot("lovable.platform.adapter", "Lovable", ConnectorAuthState.DISCONNECTED, "MCP", capabilitySummary = "", honestStatusNote = "Not connected")
        val replit = ConnectorStatusSnapshot("replit.platform.adapter", "Replit", ConnectorAuthState.REPO_WORKFLOW_ONLY, "Git", capabilitySummary = "", honestStatusNote = "Repo workflow only")
        val github = ConnectorStatusSnapshot("github.repository.sync", "GitHub", ConnectorAuthState.DISCONNECTED, "REST", capabilitySummary = "", honestStatusNote = "Not connected")

        val matrix = AppIntelligenceEngine.evaluateAcceptanceMatrix(
            lovableStatus = lovable,
            replitStatus = replit,
            githubStatus = github,
            apps = emptyList(),
            hasComparedCommits = false,
            hasProbedDeployment = false,
            hasInspectedSourceFile = false
        )
        assertEquals(MuseCapabilityStatus.PLANNED, matrix.first { it.id == "LV-1" }.status)
        assertEquals(MuseCapabilityStatus.PLANNED, matrix.first { it.id == "RP-1" }.status)
        assertEquals(MuseCapabilityStatus.VERIFIED, matrix.first { it.id == "SH-4" }.status) // branch protection always active
    }

    @Test
    fun testVaultStoreMaskAndClearWithoutPlaintextLeak() {
        val vault = AppBuilderCredentialVault(context)
        vault.clearAll()
        assertFalse(vault.hasSecret(CredentialProviderKey.GITHUB_TOKEN))

        vault.storeSecret(CredentialProviderKey.GITHUB_TOKEN, "ghp_testtoken1234567890ABCD")
        assertTrue(vault.hasSecret(CredentialProviderKey.GITHUB_TOKEN))
        assertEquals("ghp_testtoken1234567890ABCD", vault.getSecret(CredentialProviderKey.GITHUB_TOKEN))

        val preview = vault.getMaskedPreview(CredentialProviderKey.GITHUB_TOKEN)
        assertFalse(preview.contains("ghp_"))
        assertTrue(preview.endsWith("ABCD (27 chars)"))

        vault.clear(CredentialProviderKey.GITHUB_TOKEN)
        assertNull(vault.getSecret(CredentialProviderKey.GITHUB_TOKEN))
    }

    @Test
    fun testSignedAuditChainAndHumanApprovalWorkflow() = runBlocking {
        val digest1 = repository.recordSignedSyncEvent(
            applicationId = "gh_anika_web",
            serviceId = "lovable.platform.adapter",
            platform = "LOVABLE",
            action = "INSPECT",
            status = "SUCCESS",
            detail = "Inspected with Bearer secret_should_be_scrubbed"
        )
        val digest2 = repository.recordSignedSyncEvent(
            applicationId = "gh_anika_web",
            serviceId = "anika.app.builder.bridge",
            platform = "REPLIT",
            action = "BRANCH",
            status = "SUCCESS",
            detail = "Created muse/v91-sync"
        )
        assertNotEquals(digest1, digest2)
        val logs = repository.recentSyncLogs.first()
        assertEquals(2, logs.size)
        assertEquals(digest1, logs.first { it.auditDigest == digest2 }.previousDigest)
        assertFalse(logs.any { it.detail.contains("secret_should_be_scrubbed") })

        val approvalId = repository.enqueueApproval(
            applicationId = "gh_anika_web",
            applicationName = "Anika Web",
            actionType = ApprovalActionType.PRODUCTION_DEPLOY,
            sourcePlatform = "LOVABLE",
            targetPlatform = "REPLIT",
            branchName = "muse/v91-sync",
            summary = "Promote verified build to production"
        )

        // Reject missing rationale
        assertTrue(repository.decideApproval(approvalId, true, "Leonard", "ok").isFailure)
        // Accept valid human approval
        assertTrue(repository.decideApproval(approvalId, true, "Leonard Garcia", "All integration tests passed on isolated branch.").isSuccess)

        val decided = db.externalAppApprovalDao().getById(approvalId)
        assertEquals(ApprovalDecisionStatus.APPROVED.name, decided?.decisionStatus)
        assertEquals("Leonard Garcia", decided?.approverName)

        val steps = AppIntelligenceEngine.build12StepBridgeWorkflow(
            selectedApp = ExternalAppRegistryEntity(
                applicationId = "gh_anika_web",
                applicationName = "Anika Web",
                platformOrigin = "LOVABLE",
                lastInspectionDateMs = 1764940000000L,
                healthScore = 88
            ),
            path = BridgeWorkflowPath.LOVABLE_TO_REPLIT_VIA_GITHUB,
            hasFetchedSource = true,
            createdBranchName = "muse/v91-sync",
            hasPendingApproval = false,
            hasApprovedRelease = true
        )
        assertEquals(12, steps.size)
        assertEquals(MuseCapabilityStatus.VERIFIED, steps[7].status) // step 8 isolated branch
        assertEquals(MuseCapabilityStatus.OPERATIONAL, steps[10].status) // step 11 approved
    }

    @Test
    fun testExplicitMigration6To7PreservesPreExistingRows() {
        val dbName = "test_migration_6_7.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE `muse_tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL)")
                        db.execSQL("INSERT INTO `muse_tasks` (`title`) VALUES ('Preserve legacy v6 task')")
                    }
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        val writable = helper.writableDatabase
        AnikaDatabase.MIGRATION_6_7.migrate(writable)

        // Verify legacy table row intact
        writable.query("SELECT title FROM muse_tasks").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Preserve legacy v6 task", c.getString(0))
        }

        // Verify all 3 new v7 tables exist and accept writes
        writable.execSQL(
            """
            INSERT INTO `external_app_registry` (
                `applicationId`, `applicationName`, `platformOrigin`, `workspaceId`, `projectId`,
                `repositoryUrl`, `primaryLanguage`, `frontendFramework`, `backendFramework`,
                `databaseTechnology`, `authProvider`, `deploymentProvider`, `applicationUrl`,
                `lastSyncedCommit`, `lastInspectionDateMs`, `buildStatus`, `testStatus`,
                `securityStatus`, `ownershipPermissions`, `defaultBranch`, `healthScore`,
                `backendCompletenessScore`, `detectionSignals`, `sourceOfTruthNote`,
                `isOriginalPreserved`, `updatedAtMs`
            ) VALUES (
                'app_1', 'Anika Portal', 'LOVABLE', 'ws_1', 'proj_1',
                'https://github.com/anika/portal', 'TypeScript', 'React', 'Supabase',
                'PostgreSQL', 'Supabase Auth', 'Lovable Cloud', 'https://portal.lovable.app',
                'abc1234', 1000, 'SUCCESS', 'CI_PASSING',
                'VERIFIED_CLEAN', 'admin', 'main', 92,
                90, 'lovable-tagger', 'Original preserved',
                1, 1000
            )
            """.trimIndent()
        )
        writable.query("SELECT applicationName, healthScore FROM external_app_registry WHERE applicationId = 'app_1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Anika Portal", c.getString(0))
            assertEquals(92, c.getInt(1))
        }

        writable.close()
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun replitConnectorSpecificationCoversFiveLayerArchitectureWithoutExternalVendors() {
        val replitStatus = ConnectorStatusSnapshot(
            serviceId = "replit.platform.adapter",
            platformName = "Replit",
            authState = ConnectorAuthState.REPO_WORKFLOW_ONLY,
            connectionMode = "GitHub/GitLab Repo Workflow",
            honestStatusNote = "Uses official Git APIs only.",
            capabilitySummary = "Discover, inspect, probe"
        )
        val githubStatus = ConnectorStatusSnapshot(
            serviceId = "github.sync.adapter",
            platformName = "GitHub",
            authState = ConnectorAuthState.DISCONNECTED,
            connectionMode = "GitHub REST API v3",
            honestStatusNote = "Not connected",
            capabilitySummary = "Sync"
        )
        val spec = AppIntelligenceEngine.buildReplitConnectorSpecification(
            replitStatus = replitStatus,
            githubStatus = githubStatus,
            replitApps = emptyList()
        )
        assertTrue(spec.contains("replit.platform.adapter"))
        assertTrue(spec.contains("REPO_WORKFLOW_ONLY"))
        assertTrue(spec.contains("**Lovable**"))
        assertTrue(spec.contains("**Replit**"))
        assertTrue(spec.contains("**GitHub**"))
        assertTrue(spec.contains("**Meta Muse**"))
        assertTrue(spec.contains("**ANIKA NEXUS**"))
        assertTrue(spec.contains("RP-1") && spec.contains("RP-5"))
        assertFalse(spec.contains("azumo", ignoreCase = true))
    }

    @Test
    fun mcpCallToolRejectsNonHttpsPrivateHostsAndInvalidToolNames() = runBlocking {
        val adapter = com.example.network.StandardMcpJsonRpcAdapter("lovable.platform.adapter")
        assertTrue(adapter.callTool("http://example.com/mcp", "tok", "list_projects").isFailure)
        assertTrue(adapter.callTool("https://127.0.0.1/mcp", "tok", "list_projects").isFailure)
        assertTrue(adapter.callTool("https://example.com/mcp", "tok", "bad tool name; rm").isFailure)
        assertTrue(adapter.callTool("https://example.com/mcp", "", "list_projects").isFailure)
    }
}
