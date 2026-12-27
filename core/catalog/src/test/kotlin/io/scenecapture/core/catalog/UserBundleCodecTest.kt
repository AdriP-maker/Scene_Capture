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

    @Test(expected = IllegalArgumentException::class)
    fun `rechaza respaldo mayor al limite de 2MB`() {
        val huge = "{\"schemaVersion\":1,\"kind\":\"user-bundle\",\"pad\":\"" +
            "a".repeat(UserBundleCodec.MAX_BUNDLE_BYTES + 16) + "\"}"
        UserBundleCodec.decodeBundle(huge)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rechaza override de camara con CoC cero`() {
        val raw = """
            {"schemaVersion":1,"kind":"user-bundle","entities":[
              {"origin":"user","kind":"camera","id":"user.bad-cam","basedOn":"canon.eos-r100",
               "overrides":{"sensor":{"cocMmOverride":0.0}}}
            ]}
        """.trimIndent()
        UserBundleCodec.decodeBundle(raw)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rechaza override de camara con CoC negativo`() {
        val raw = """
            {"schemaVersion":1,"kind":"user-bundle","entities":[
              {"origin":"user","kind":"camera","id":"user.bad-cam","basedOn":"canon.eos-r100",
               "overrides":{"sensor":{"cocMmOverride":-0.02}}}
            ]}
        """.trimIndent()
        UserBundleCodec.decodeBundle(raw)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rechaza lente con focalMin mayor que focalMax`() {
        val raw = """
            {"schemaVersion":1,"kind":"user-bundle","entities":[
              {"origin":"user","kind":"lens","id":"user.bad-lens","brand":"X","model":"Y",
               "mounts":["canon.rf"],"coverage":"aps-c","type":"zoom","projection":"rectilinear",
               "focalLengthMm":{"min":85.0,"max":24.0},"maxAperture":2.8,
               "minAperture":16.0,"minFocusDistanceM":0.5,
               "meta":{"sources":[{"url":"local:test","retrieved":"2026-12-27"}],"verification":"community"}}
            ]}
        """.trimIndent()
        UserBundleCodec.decodeBundle(raw)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rechaza lente con apertura maxima mayor que minAperture`() {
        val raw = """
            {"schemaVersion":1,"kind":"user-bundle","entities":[
              {"origin":"user","kind":"lens","id":"user.bad-lens","brand":"X","model":"Y",
               "mounts":["canon.rf"],"coverage":"aps-c","type":"prime","projection":"rectilinear",
               "focalLengthMm":{"min":50.0,"max":50.0},"maxAperture":32.0,
               "minAperture":16.0,"minFocusDistanceM":0.5,
               "meta":{"sources":[{"url":"local:test","retrieved":"2026-12-27"}],"verification":"community"}}
            ]}
        """.trimIndent()
        UserBundleCodec.decodeBundle(raw)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rechaza lente con MFD cero`() {
        val raw = """
            {"schemaVersion":1,"kind":"user-bundle","entities":[
              {"origin":"user","kind":"lens","id":"user.bad-lens","brand":"X","model":"Y",
               "mounts":["canon.rf"],"coverage":"aps-c","type":"prime","projection":"rectilinear",
               "focalLengthMm":{"min":50.0,"max":50.0},"maxAperture":1.8,
               "minAperture":16.0,"minFocusDistanceM":0.0,
               "meta":{"sources":[{"url":"local:test","retrieved":"2026-12-27"}],"verification":"community"}}
            ]}
        """.trimIndent()
        UserBundleCodec.decodeBundle(raw)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rechaza adaptador con factor optico fuera de rango`() {
        val raw = """
            {"schemaVersion":1,"kind":"user-bundle","entities":[
              {"origin":"user","kind":"adapter","id":"user.bad-ad","brand":"X","model":"Y",
               "lensMount":"canon.ef","bodyMount":"canon.rf","type":"teleconverter",
               "opticalFactor":9.0,"electronic":false,
               "meta":{"sources":[{"url":"local:test","checkedAt":"2026-12-27"}],"verification":"community"}}
            ]}
        """.trimIndent()
        UserBundleCodec.decodeBundle(raw)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rechaza calibracion con pendiente cero`() {
        val raw = """
            {"schemaVersion":1,"kind":"user-bundle","entities":[
              {"origin":"user","kind":"phone-calibration","id":"user.bad-cal",
               "device":{"manufacturer":"Test","model":"Phone"},
               "lensSignature":{"focalMm":6.0,"sensorWidthMm":8.0,"sensorHeightMm":6.0,"tolerance":0.08},
               "meter":{"slope":0.0,"interceptEv":0.0,"samples":3,"rSquared":1.0,"reference":"Gray"},
               "meta":{"sources":[{"url":"local:test","checkedAt":"2026-12-27"}],"verification":"community"}}
            ]}
        """.trimIndent()
        UserBundleCodec.decodeBundle(raw)
    }
}
