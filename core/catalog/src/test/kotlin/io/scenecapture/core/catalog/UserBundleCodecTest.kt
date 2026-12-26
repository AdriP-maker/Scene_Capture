package io.scenecapture.core.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UserBundleCodecTest {
    @Test
    fun `decodifica fixture user-bundle-r100 y soporta round-trip`() {
        val fixture = listOf(
            File("../../catalog/tools/test/fixtures/valid/user-bundle-r100.json"),
            File("catalog/tools/test/fixtures/valid/user-bundle-r100.json"),
        ).firstOrNull { it.exists() }
            ?: error("No se encontró user-bundle-r100.json desde ${File(".").absolutePath}")

        val parsed = UserBundleCodec.decodeBundle(fixture.readText())
        assertEquals(1, parsed.schemaVersion)
        assertEquals(1, parsed.overrides.size)
        assertEquals("user.mi-r100", parsed.overrides.first().id)
        assertEquals("canon.eos-r100", parsed.overrides.first().basedOn)
        assertEquals(1, parsed.customLenses.size)
        assertEquals("user.helios-44-2", parsed.customLenses.first().id)
        assertEquals(1, parsed.customCalibrations.size)
        assertEquals("user.cal-s23-main", parsed.customCalibrations.first().id)
        assertEquals(1, parsed.kits.size)
        assertEquals("user.kit-calle", parsed.kits.first().id)

        val encoded = UserBundleCodec.encodeBundle(
            appId = parsed.appId,
            appVersion = parsed.appVersion,
            exportedAt = parsed.exportedAt,
            overrides = parsed.overrides,
            customCameras = parsed.customCameras,
            customLenses = parsed.customLenses,
            customAdapters = parsed.customAdapters,
            customCalibrations = parsed.customCalibrations,
            kits = parsed.kits,
        )
        val reparsed = UserBundleCodec.decodeBundle(encoded)
        assertEquals(parsed.overrides.map { it.id }, reparsed.overrides.map { it.id })
        assertEquals(parsed.customLenses.map { it.id }, reparsed.customLenses.map { it.id })
        assertEquals(parsed.customCalibrations.map { it.id }, reparsed.customCalibrations.map { it.id })
        assertEquals(parsed.kits.map { it.id }, reparsed.kits.map { it.id })
        assertTrue(encoded.contains("\"kind\": \"user-bundle\""))
    }
}
