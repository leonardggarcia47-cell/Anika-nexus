package com.example

import com.example.domain.BuildInfraToolsEngine
import com.example.domain.BuildProvenanceSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildInfraToolsUnitTest {

    @Test
    fun `build gates evaluate sdk36, preserved applicationId, signing cert, and export provenance json`() {
        val snapshot = BuildProvenanceSnapshot(
            applicationId = "com.aistudio.anikanexus.osckyd",
            versionName = "2.0",
            versionCode = 2L,
            compileSdk = 36,
            targetSdk = 36,
            minSdk = 24,
            buildType = "debug",
            isDebuggable = true,
            targetDeviceProfile = "Motorola moto g (2025) XT2513V",
            signingCertSha256 = "AA:BB:CC:DD:EE:FF",
            apkSizeBytes = 12_345_678L,
            apkSha256Hex = "0x1234abcd"
        )
        val gates = BuildInfraToolsEngine.evaluateBuildGates(snapshot)
        assertEquals(5, gates.size)
        assertTrue(gates.all { it.passed })

        val json = BuildInfraToolsEngine.exportBuildProvenanceJson(snapshot, gates, "v2.0-rc1")
        assertTrue(json.contains("anika-build-provenance-v1"))
        assertTrue(json.contains("com.aistudio.anikanexus.osckyd"))
        assertTrue(json.contains("v2.0-rc1"))
    }

    @Test
    fun `artifact attestor calculates deterministic SHA-256, SHA-512, Keccak-256 and compares peer digests`() {
        val noPeer = BuildInfraToolsEngine.computeArtifactDigests("anika-release-payload")
        assertEquals(21, noPeer.byteLength)
        assertTrue(noPeer.sha256Hex.startsWith("0x"))
        assertEquals(66, noPeer.sha256Hex.length)
        assertEquals(130, noPeer.sha512Hex.length)
        assertEquals(66, noPeer.keccak256Hex.length)
        assertNull(noPeer.isDigestMatchWithPeer)

        val matchingSha = BuildInfraToolsEngine.computeArtifactDigests(
            payloadText = "anika-release-payload",
            expectedDigestToCompare = noPeer.sha256Hex.removePrefix("0x").uppercase()
        )
        assertEquals(true, matchingSha.isDigestMatchWithPeer)

        val matchingKeccak = BuildInfraToolsEngine.computeArtifactDigests(
            payloadText = "anika-release-payload",
            expectedDigestToCompare = noPeer.keccak256Hex
        )
        assertEquals(true, matchingKeccak.isDigestMatchWithPeer)

        val mismatch = BuildInfraToolsEngine.computeArtifactDigests(
            payloadText = "anika-release-payload",
            expectedDigestToCompare = "0x0000"
        )
        assertEquals(false, mismatch.isDigestMatchWithPeer)
    }

    @Test
    fun `batch catalog auditor detects and validates EVM addresses, GS1 barcodes, and ISRCs`() {
        val input = """
            US-ANI-26-00401
            0x94f1a95d6f2c29a4a1ac98e5fe25ffd70e8a64bf
            036000291452
            0xinvalidaddress
            BAD-ISRC
        """.trimIndent()

        val rows = BuildInfraToolsEngine.auditBatchRecords(input)
        assertEquals(5, rows.size)

        assertTrue(rows[0].isValid)
        assertEquals("ISO 3901 ISRC", rows[0].detectedType)

        assertTrue(rows[1].isValid)
        assertEquals("Base / EVM Address", rows[1].detectedType)
        assertEquals("0x94f1a95D6f2C29a4a1aC98E5fe25FFd70E8A64BF", rows[1].normalizedValue)

        assertTrue(rows[2].isValid)
        assertEquals("UPC-A (12-digit)", rows[2].detectedType)

        assertFalse(rows[3].isValid)
        assertFalse(rows[4].isValid)
    }
}
