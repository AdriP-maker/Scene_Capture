package io.scenecapture.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.scenecapture.core.catalog.AdapterSpec
import io.scenecapture.core.catalog.AperturePoint
import io.scenecapture.core.catalog.CameraSpec
import io.scenecapture.core.catalog.CatalogBundle
import io.scenecapture.core.catalog.CatalogRepository
import io.scenecapture.core.catalog.DeviceInfoSpec
import io.scenecapture.core.catalog.EntityMeta
import io.scenecapture.core.catalog.FocalRangeSpec
import io.scenecapture.core.catalog.KitSpec
import io.scenecapture.core.catalog.LensSignatureSpec
import io.scenecapture.core.catalog.LensSpec
import io.scenecapture.core.catalog.MaxAperture
import io.scenecapture.core.catalog.MeterCalibrationSpec
import io.scenecapture.core.catalog.MountSpec
import io.scenecapture.core.catalog.PhoneCalibrationSpec
import io.scenecapture.core.catalog.SensorSpec
import io.scenecapture.core.catalog.SourceRef
import io.scenecapture.core.optics.CocCriterion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class UserCatalogAndPrefsAndroidTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun testMeta() = EntityMeta(
        sources = listOf(SourceRef(url = "local:test", retrieved = "2026-12-26")),
        verification = "community",
    )

    private fun fixtureBundle(): CatalogBundle = CatalogBundle(
        schemaVersion = 1,
        generatedAt = "2026-12-26T00:00:00Z",
        mounts = listOf(
            MountSpec(id = "canon.rf", name = "Canon RF", brand = "Canon", flangeDistanceMm = 20.0, meta = testMeta()),
            MountSpec(id = "canon.ef", name = "Canon EF", brand = "Canon", flangeDistanceMm = 44.0, meta = testMeta()),
            MountSpec(id = "m42.m42", name = "M42", brand = "Generic", flangeDistanceMm = 45.46, meta = testMeta()),
        ),
        cameras = listOf(
            CameraSpec(
                id = CatalogRepository.DEFAULT_CAMERA_ID,
                brand = "Canon",
                model = "EOS R100",
                mount = "canon.rf",
                sensor = SensorSpec(format = "aps-c", widthMm = 22.3, heightMm = 14.9),
                meta = testMeta(),
            ),
        ),
        lenses = listOf(
            LensSpec(
                id = CatalogRepository.DEFAULT_LENS_ID,
                brand = "Canon",
                model = "RF-S 18-45mm F4.5-6.3 IS STM",
                mounts = listOf("canon.rf"),
                coverage = "aps-c",
                type = "zoom",
                projection = "rectilinear",
                focalLengthMm = FocalRangeSpec(18.0, 45.0),
                maxAperture = MaxAperture.Variable(
                    listOf(AperturePoint(18.0, 4.5), AperturePoint(45.0, 6.3))
                ),
                minAperture = 32.0,
                minFocusDistanceM = 0.2,
                meta = testMeta(),
            ),
            LensSpec(
                id = "canon.rf-50mm-f1.8-stm",
                brand = "Canon",
                model = "RF 50mm F1.8 STM",
                mounts = listOf("canon.rf"),
                coverage = "full-frame",
                type = "prime",
                projection = "rectilinear",
                focalLengthMm = FocalRangeSpec(50.0, 50.0),
                maxAperture = MaxAperture.Fixed(1.8),
                minAperture = 22.0,
                minFocusDistanceM = 0.3,
                meta = testMeta(),
            ),
        ),
        adapters = listOf(
            AdapterSpec(
                id = "canon.ef-eos-r",
                brand = "Canon",
                model = "EF-EOS R",
                lensMount = "canon.ef",
                bodyMount = "canon.rf",
                type = "mechanical",
                opticalFactor = 1.0,
                electronic = true,
                meta = testMeta(),
            ),
        ),
    )

    @Test
    fun sqliteWalSeedsDefaultKitAndProtectsCommunityEntitiesFromDeletion() {
        val dbName = "test_catalog_${UUID.randomUUID()}.db"
        var store: UserCatalogStore? = null
        var reopened: UserCatalogStore? = null
        try {
            store = UserCatalogStore(context, fixtureBundle(), dbName)
            assertTrue(store.repository.value.kits.any { it.id == UserCatalogStore.DEFAULT_KIT_ID })

            // Intentar eliminar entidad comunitaria no debe borrarla
            store.deleteEntity(CatalogRepository.DEFAULT_CAMERA_ID)
            assertNotNull(store.repository.value.findCamera(CatalogRepository.DEFAULT_CAMERA_ID))

            // Guardar override RFC 7396 y reabrir el almacén para verificar persistencia SQLite WAL
            val patch = buildJsonObject {
                put("model", JsonPrimitive("EOS R100 Custom"))
                put("sensor", buildJsonObject { put("cocMmOverride", JsonPrimitive(0.015)) })
            }
            store.saveCameraOverride("user.r100-custom", CatalogRepository.DEFAULT_CAMERA_ID, patch)
            store.close()
            store = null

            reopened = UserCatalogStore(context, fixtureBundle(), dbName)
            val customCam = reopened.repository.value.findCamera("user.r100-custom")
            assertNotNull(customCam)
            assertEquals("EOS R100 Custom", customCam!!.model)
            assertEquals(22.3, customCam.sensor.widthMm, 0.001)
            assertEquals(0.015, customCam.sensor.cocMmOverride!!, 0.0001)
        } finally {
            store?.close()
            reopened?.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun scBundleExportWipeAndImportRoundTripRestoresAllUserEntities() {
        val dbName = "test_bundle_${UUID.randomUUID()}.db"
        val store = UserCatalogStore(context, fixtureBundle(), dbName)
        try {
            val overridePatch = buildJsonObject {
                put("model", JsonPrimitive("EOS R100 Field"))
                put("sensor", buildJsonObject { put("cocMmOverride", JsonPrimitive(0.016)) })
            }
            store.saveCameraOverride("user.r100-field", CatalogRepository.DEFAULT_CAMERA_ID, overridePatch)
            store.saveCustomLens(
                LensSpec(
                    id = "user.helios-44-2",
                    brand = "Vintage",
                    model = "Helios 44-2 58mm f/2",
                    mounts = listOf("m42.m42"),
                    coverage = "full-frame",
                    type = "prime",
                    projection = "rectilinear",
                    focalLengthMm = FocalRangeSpec(58.0, 58.0),
                    maxAperture = MaxAperture.Fixed(2.0),
                    minAperture = 16.0,
                    minFocusDistanceM = 0.5,
                    meta = testMeta(),
                )
            )
            store.saveCustomAdapter(
                AdapterSpec(
                    id = "user.m42-rf",
                    brand = "Generic",
                    model = "M42-RF",
                    lensMount = "m42.m42",
                    bodyMount = "canon.rf",
                    type = "mechanical",
                    opticalFactor = 1.0,
                    electronic = false,
                    meta = testMeta(),
                )
            )
            store.saveKit(
                KitSpec(
                    id = "user.kit-vintage",
                    name = "Kit Vintage",
                    camera = "user.r100-field",
                    lenses = listOf("user.helios-44-2"),
                    adapters = listOf("user.m42-rf"),
                )
            )
            store.savePhoneCalibration(
                PhoneCalibrationSpec(
                    id = "user.cal-s23-main",
                    device = DeviceInfoSpec(manufacturer = "samsung", model = "SM-S916U"),
                    lensSignature = LensSignatureSpec(
                        focalMm = 5.4,
                        sensorWidthMm = 8.16,
                        sensorHeightMm = 6.12,
                        tolerance = 0.05,
                    ),
                    meter = MeterCalibrationSpec(
                        slope = 1.0,
                        interceptEv = -0.2,
                        samples = 3,
                        rSquared = 0.999,
                        reference = "Carta gris 18 %",
                    ),
                    meta = testMeta(),
                )
            )

            val exported = store.exportScBundleJson("io.scenecapture.app.foss", "0.2.0")

            // Borra todas las entidades del usuario y verifica su eliminación
            store.deleteEntity("user.r100-field")
            store.deleteEntity("user.helios-44-2")
            store.deleteEntity("user.m42-rf")
            store.deleteEntity("user.cal-s23-main")
            store.deleteKit("user.kit-vintage")
            assertNull(store.repository.value.findCamera("user.r100-field"))
            assertNull(store.repository.value.findLens("user.helios-44-2"))
            assertNull(store.repository.value.findAdapter("user.m42-rf"))
            assertNull(store.repository.value.findCalibration("user.cal-s23-main"))
            assertTrue(store.repository.value.kits.none { it.id == "user.kit-vintage" })

            // Reimporta el bundle y comprueba restauración completa
            val summary = store.importScBundleJson(exported)
            assertEquals(1, summary.overridesImported)
            assertEquals(1, summary.lensesImported)
            assertEquals(1, summary.adaptersImported)
            assertEquals(1, summary.calibrationsImported)
            assertTrue(summary.kitsImported >= 1)

            assertNotNull(store.repository.value.findCamera("user.r100-field"))
            assertNotNull(store.repository.value.findLens("user.helios-44-2"))
            assertNotNull(store.repository.value.findAdapter("user.m42-rf"))
            assertNotNull(store.repository.value.findCalibration("user.cal-s23-main"))
            assertTrue(store.repository.value.kits.any { it.id == "user.kit-vintage" })
        } finally {
            store.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun userPreferencesRepositoryPersistsAllFieldSettings() = runBlocking {
        val prefsFile = File(context.cacheDir, "test_prefs_${UUID.randomUUID()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = scope,
                produceFile = { prefsFile },
            )
            val repo = UserPreferencesRepository(dataStore)

            repo.setKitSelection(
                cameraId = "user.r100-field",
                lensId = "user.helios-44-2",
                adapterId = "user.m42-rf",
            )
            repo.setCocCriterion(CocCriterion.ZEISS)
            repo.setCompositionGuide(CompositionGuide.GOLDEN_RATIO)
            repo.setAspectMask(AspectMask.CINE_239)
            repo.setFrameOrientation(SimulatedFrameOrientation.PORTRAIT)
            repo.setShowSafeZones(true)
            repo.setSpotMetering(true)
            repo.setPinnedPhysicalLensKey("2")
            repo.setMeterCalibratedMode(true)
            repo.setEvCompensation(-0.7)
            repo.setSelectedCalibrationId("user.cal-s23-main")
            repo.setObserverLocation(40.4168, -3.7038, "Madrid")
            repo.setOverlayMode(ViewfinderOverlayMode.FALSE_COLOR)
            repo.setSceneAssistEnabled(true)
            repo.setOnboardingCompleted(true)

            val loaded = repo.preferences.first()
            assertEquals("user.r100-field", loaded.selectedCameraId)
            assertEquals("user.helios-44-2", loaded.selectedLensId)
            assertEquals("user.m42-rf", loaded.selectedAdapterId)
            assertEquals(CocCriterion.ZEISS, loaded.cocCriterion)
            assertEquals(CompositionGuide.GOLDEN_RATIO, loaded.compositionGuide)
            assertEquals(AspectMask.CINE_239, loaded.aspectMask)
            assertEquals(SimulatedFrameOrientation.PORTRAIT, loaded.frameOrientation)
            assertTrue(loaded.showSafeZones)
            assertTrue(loaded.spotMetering)
            assertEquals("2", loaded.pinnedPhysicalLensKey)
            assertTrue(loaded.meterCalibratedMode)
            assertEquals(-0.7, loaded.evCompensation, 0.001)
            assertEquals("user.cal-s23-main", loaded.selectedCalibrationId)
            assertEquals(40.4168, loaded.observerLatDeg, 0.0001)
            assertEquals(-3.7038, loaded.observerLonDeg, 0.0001)
            assertEquals("Madrid", loaded.observerLocationLabel)
            assertEquals(ViewfinderOverlayMode.FALSE_COLOR, loaded.overlayMode)
            assertTrue(loaded.sceneAssistEnabled)
            assertTrue(loaded.onboardingCompleted)

            repo.setPinnedPhysicalLensKey(null)
            repo.selectLens(CatalogRepository.DEFAULT_LENS_ID, adapterId = null)
            val cleared = repo.preferences.first()
            assertNull(cleared.pinnedPhysicalLensKey)
            assertNull(cleared.selectedAdapterId)
            assertEquals(CatalogRepository.DEFAULT_LENS_ID, cleared.selectedLensId)
        } finally {
            scope.cancel()
            prefsFile.delete()
        }
    }
}
