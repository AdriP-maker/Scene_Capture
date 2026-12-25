package io.scenecapture.camera.hal

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.os.Build

/**
 * Sondea las cámaras físicas del dispositivo directamente a través de Camera2 API,
 * sin depender de tablas fijas por modelo de teléfono.
 */
class LensProber(private val context: Context) {
    fun probeBackLenses(): DeviceCameraReport {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val openableIds = try {
            manager.cameraIdList.toSet()
        } catch (e: Exception) {
            return DeviceCameraReport(
                manufacturer = Build.MANUFACTURER,
                model = Build.MODEL,
                androidSdk = Build.VERSION.SDK_INT,
                overallTier = HardwareSupportTier.UNSUPPORTED,
                backLenses = emptyList(),
                hasLogicalMultiCamera = false,
                probeWarning = "No se pudo consultar cameraIdList: ${e.message ?: e::class.simpleName}",
            )
        }

        val discovered = mutableListOf<PhysicalLensInfo>()
        var foundLogicalMulti = false
        var warning: String? = null

        for (logicalId in openableIds) {
            val logicalChars = try {
                manager.getCameraCharacteristics(logicalId)
            } catch (e: Exception) {
                warning = "Acceso parcial a características (concede el permiso de cámara si faltan lentes físicos)."
                continue
            }

            if (logicalChars.get(CameraCharacteristics.LENS_FACING) != CameraMetadata.LENS_FACING_BACK) {
                continue
            }

            val caps = logicalChars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.toSet().orEmpty()
            val isLogicalMulti =
                CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA in caps

            if (isLogicalMulti) {
                foundLogicalMulti = true
                val physicalIds = logicalChars.physicalCameraIds
                if (physicalIds.isNotEmpty()) {
                    for (pid in physicalIds) {
                        val physChars = try {
                            manager.getCameraCharacteristics(pid)
                        } catch (_: Exception) {
                            warning = "Algunos sensores físicos requieren permiso CAMERA para leer sus parámetros."
                            continue
                        }
                        discovered += describeLens(
                            logicalId = logicalId,
                            physicalId = pid,
                            isLogicalChild = true,
                            chars = physChars,
                            parentLogicalChars = logicalChars,
                            isDirectlyOpenable = pid in openableIds,
                        )
                    }
                    continue
                }
            }

            discovered += describeLens(
                logicalId = logicalId,
                physicalId = null,
                isLogicalChild = false,
                chars = logicalChars,
                parentLogicalChars = logicalChars,
                isDirectlyOpenable = true,
            )
        }

        val unique = discovered
            .distinctBy { it.physicalCameraId ?: it.logicalCameraId }
            .sortedBy { it.equivalentFocal35Mm }

        val overallTier = when {
            unique.any { it.hardwareSupportTier == HardwareSupportTier.LEVEL_3 } -> HardwareSupportTier.LEVEL_3
            unique.any { it.hardwareSupportTier == HardwareSupportTier.FULL } -> HardwareSupportTier.FULL
            unique.any { it.hardwareSupportTier == HardwareSupportTier.BASIC_LIMITED } -> HardwareSupportTier.BASIC_LIMITED
            else -> HardwareSupportTier.UNSUPPORTED
        }

        return DeviceCameraReport(
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            androidSdk = Build.VERSION.SDK_INT,
            overallTier = overallTier,
            backLenses = unique,
            hasLogicalMultiCamera = foundLogicalMulti,
            probeWarning = warning,
        )
    }

    private fun describeLens(
        logicalId: String,
        physicalId: String?,
        isLogicalChild: Boolean,
        chars: CameraCharacteristics,
        parentLogicalChars: CameraCharacteristics,
        isDirectlyOpenable: Boolean,
    ): PhysicalLensInfo {
        val logicalLevel = parentLogicalChars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
        val tier = HardwareSupportTier.fromHardwareLevel(logicalLevel)

        val caps = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.toSet().orEmpty()
        val supportsManual = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in caps
        val supportsRaw = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_RAW in caps
        val supportsDepth = CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT in caps

        val physSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val pixelArray = chars.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)
        val activeArray = chars.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)

        val widthMm = if (physSize != null && pixelArray != null && activeArray != null && pixelArray.width > 0) {
            physSize.width * (activeArray.width().toFloat() / pixelArray.width.toFloat())
        } else {
            physSize?.width ?: 0f
        }
        val heightMm = if (physSize != null && pixelArray != null && activeArray != null && pixelArray.height > 0) {
            physSize.height * (activeArray.height().toFloat() / pixelArray.height.toFloat())
        } else {
            physSize?.height ?: 0f
        }

        val focals = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.toList().orEmpty()
        val apertures = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.toList().orEmpty()
        val minFocus = chars.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
        val focusCal = when (chars.get(CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION)) {
            CameraMetadata.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_CALIBRATED -> FocusCalibrationState.CALIBRATED
            CameraMetadata.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_APPROXIMATE -> FocusCalibrationState.APPROXIMATE
            CameraMetadata.LENS_INFO_FOCUS_DISTANCE_CALIBRATION_UNCALIBRATED -> FocusCalibrationState.UNCALIBRATED
            else -> FocusCalibrationState.UNKNOWN
        }

        val isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        val expRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        val sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION)
            ?: parentLogicalChars.get(CameraCharacteristics.SENSOR_ORIENTATION)
            ?: 90

        val lockStrategy = when {
            isLogicalChild && tier.supportsFullPhysicalControl -> PhysicalLockStrategy.PHYSICAL_STREAM_ON_LOGICAL
            isDirectlyOpenable -> PhysicalLockStrategy.DIRECT_PHYSICAL_CAMERA_ID
            else -> PhysicalLockStrategy.ZOOM_RATIO_WATCHDOG_FALLBACK
        }

        return PhysicalLensInfo(
            logicalCameraId = logicalId,
            physicalCameraId = physicalId,
            isLogicalMultiCameraChild = isLogicalChild,
            facingBack = true,
            focalLengthsMm = focals,
            activeSensorWidthMm = widthMm,
            activeSensorHeightMm = heightMm,
            apertures = apertures,
            minFocusDiopters = minFocus,
            focusCalibration = focusCal,
            isoMin = isoRange?.lower,
            isoMax = isoRange?.upper,
            exposureTimeMinNs = expRange?.lower,
            exposureTimeMaxNs = expRange?.upper,
            hardwareSupportTier = tier,
            supportsManualSensor = supportsManual,
            supportsRaw = supportsRaw,
            supportsDepthOutput = supportsDepth,
            lockStrategy = lockStrategy,
            isDirectlyOpenable = isDirectlyOpenable,
            sensorOrientationDeg = sensorOrientation,
        )
    }
}
