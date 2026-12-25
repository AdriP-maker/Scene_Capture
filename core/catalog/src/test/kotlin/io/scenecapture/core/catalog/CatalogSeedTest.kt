package io.scenecapture.core.catalog

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CatalogSeedTest {
    private val json = CatalogJson.instance

    private fun loadSeedBundle(): CatalogBundle {
        // Gradle ejecuta los tests con cwd = core/catalog
        val dataDir = listOf(File("../../catalog/data"), File("catalog/data"))
            .firstOrNull { it.exists() && it.isDirectory }
            ?: error("No se encontró catalog/data desde ${File(".").absolutePath}")

        val mounts = mutableListOf<MountSpec>()
        val cameras = mutableListOf<CameraSpec>()
        val lenses = mutableListOf<LensSpec>()
        val adapters = mutableListOf<AdapterSpec>()
        val calibrations = mutableListOf<PhoneCalibrationSpec>()
        val exposureProfiles = mutableListOf<CameraExposureProfileSpec>()

        dataDir.walkTopDown()
            .filter { it.isFile && it.extension == "json" }
            .sortedBy { it.path }
            .forEach { file ->
                val text = file.readText()
                val obj = json.decodeFromString<JsonObject>(text)
                when (val kind = obj.getValue("kind").jsonPrimitive.content) {
                    "mount" -> mounts += json.decodeFromString<MountSpec>(text)
                    "camera" -> cameras += json.decodeFromString<CameraSpec>(text)
                    "lens" -> lenses += json.decodeFromString<LensSpec>(text)
                    "adapter" -> adapters += json.decodeFromString<AdapterSpec>(text)
                    "phone-calibration" -> calibrations += json.decodeFromString<PhoneCalibrationSpec>(text)
                    "camera-exposure-profile" -> exposureProfiles += json.decodeFromString<CameraExposureProfileSpec>(text)
                    else -> error("kind inesperado en ${file.path}: $kind")
                }
            }

        return CatalogBundle(
            mounts = mounts,
            cameras = cameras,
            lenses = lenses,
            adapters = adapters,
            phoneCalibrations = calibrations,
            cameraExposureProfiles = exposureProfiles,
        )
    }

    @Test
    fun `todo el catalogo semilla parsea y contiene EOS R100 con lente kit`() {
        val bundle = loadSeedBundle()
        assertEquals(9, bundle.mounts.size)
        assertEquals(9, bundle.cameras.size)
        assertEquals(11, bundle.lenses.size)
        assertEquals(3, bundle.adapters.size)
        assertEquals(1, bundle.phoneCalibrations.size)

        val repo = CatalogRepository(bundle)
        val r100 = repo.findCamera(CatalogRepository.DEFAULT_CAMERA_ID)
        assertNotNull("Debe existir canon.eos-r100", r100)
        assertEquals(22.3, r100!!.sensor.widthMm, 0.001)
        assertEquals(14.9, r100.sensor.heightMm, 0.001)
        assertEquals(false, r100.ibis)

        val kitLens = repo.findLens(CatalogRepository.DEFAULT_LENS_ID)
        assertNotNull("Debe existir canon.rf-s-18-45mm-f4.5-6.3-is-stm", kitLens)
        assertEquals(18.0, kitLens!!.focalLengthMm.min, 0.001)
        assertEquals(45.0, kitLens.focalLengthMm.max, 0.001)
        assertEquals(4.5, kitLens.maxAperture.maxFNumberAt(18.0), 0.01)
        assertEquals(6.3, kitLens.maxAperture.maxFNumberAt(45.0), 0.01)
        val midAperture = kitLens.maxAperture.maxFNumberAt(30.0)
        assertTrue("f/ a 30mm debe interpolar entre 4.5 y 6.3 (fue $midAperture)", midAperture in 5.2..5.6)

        val compatible = repo.compatibleLensesFor(r100)
        val ids = compatible.map { it.lens.id }.toSet()
        assertTrue(CatalogRepository.DEFAULT_LENS_ID in ids)
        assertTrue("canon.rf-50mm-f1.8-stm" in ids)
        assertTrue("canon.rf-85mm-f1.2l-usm" in ids)
        // Compatible vía adaptador canon.ef-eos-r
        val adaptedEf50 = compatible.firstOrNull { it.lens.id == "canon.ef-50mm-f1.8-stm" }
        assertNotNull("EF 50mm debe ser compatible vía adaptador EF-EOS R", adaptedEf50)
        assertEquals("canon.ef-eos-r", adaptedEf50!!.adapter?.id)
        assertFalse(adaptedEf50.requiresCropMode)

        // Lente APS-C sobre cuerpo Full Frame debe sugerir cropMode
        val r5 = repo.findCamera("canon.eos-r5")!!
        val kitOnR5 = repo.compatibleLensesFor(r5).first { it.lens.id == CatalogRepository.DEFAULT_LENS_ID }
        assertTrue(kitOnR5.requiresCropMode)
    }

    @Test
    fun `json merge patch personaliza canon eos r100 sin alterar el base`() {
        val repo = CatalogRepository(loadSeedBundle())
        val patch = buildJsonObject {
            put("model", JsonPrimitive("EOS R100 (alquiler #01)"))
            put("sensor", buildJsonObject {
                put("cocMmOverride", JsonPrimitive(0.019))
            })
        }
        val custom = repo.applyCameraOverride(
            basedOnId = "canon.eos-r100",
            newUserId = "user.mi-r100",
            overrides = patch,
        )
        assertEquals("user.mi-r100", custom.id)
        assertEquals("EOS R100 (alquiler #01)", custom.model)
        assertEquals(22.3, custom.sensor.widthMm, 0.001)
        assertEquals(0.019, custom.sensor.cocMmOverride!!, 0.0001)
        assertEquals("EOS R100", repo.findCamera("canon.eos-r100")!!.model)
    }
}
