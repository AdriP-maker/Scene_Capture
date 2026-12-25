package io.scenecapture.app

import android.content.Context
import io.scenecapture.camera.hal.Camera2SessionController
import io.scenecapture.camera.hal.HorizonLevelMonitor
import io.scenecapture.camera.hal.LensProber
import io.scenecapture.core.catalog.CatalogRepository
import io.scenecapture.core.data.UserCatalogStore
import io.scenecapture.core.data.UserPreferencesRepository
import io.scenecapture.core.thermal.AndroidThermalMonitor

/** Contenedor ligero de dependencias de la aplicación (Fase 1 MVP, sin KSP). */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val lensProber: LensProber by lazy { LensProber(appContext) }
    val thermalMonitor: AndroidThermalMonitor by lazy { AndroidThermalMonitor(appContext) }
    val horizonLevelMonitor: HorizonLevelMonitor by lazy { HorizonLevelMonitor(appContext) }
    val cameraController: Camera2SessionController by lazy { Camera2SessionController(appContext) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(appContext) }

    val catalogStore: UserCatalogStore by lazy {
        val jsonText = appContext.assets.open("catalog-bundle.json").bufferedReader().use { it.readText() }
        val baseBundle = CatalogRepository.parseBundle(jsonText)
        UserCatalogStore(appContext, baseBundle)
    }

    fun release() {
        cameraController.release()
        horizonLevelMonitor.stop()
        thermalMonitor.stop()
    }
}
