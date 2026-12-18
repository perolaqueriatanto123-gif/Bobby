package com.bobby.studio.streaming

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import androidx.core.content.ContextCompat

internal class CameraOverlaySource(
    private val context: Context,
    private val lensFacing: Int,
    private val width: Int,
    private val height: Int,
    private val onError: (String) -> Unit,
) {
    private val manager = context.getSystemService(CameraManager::class.java)
    private val thread = HandlerThread("BobbyStreamCamera").apply { start() }
    private val handler = Handler(thread.looper)
    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var surface: Surface? = null
    private var stopped = false

    fun start(texture: SurfaceTexture) {
        if (stopped) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            onError("Concede permiso de cámara y vuelve a iniciar la transmisión.")
            return
        }
        try {
            val id = manager.cameraIdList.firstOrNull { cameraId ->
                manager.getCameraCharacteristics(cameraId)
                    .get(CameraCharacteristics.LENS_FACING) == lensFacing
            }
            if (id == null) {
                onError("No se encontró la cámara seleccionada.")
                return
            }
            texture.setDefaultBufferSize(width, height)
            val target = Surface(texture)
            surface = target
            openCamera(id, target)
        } catch (_: CameraAccessException) {
            onError("Android no permitió abrir la cámara para la transmisión.")
        } catch (_: SecurityException) {
            onError("Concede permiso de cámara y vuelve a iniciar la transmisión.")
        }
    }

    @SuppressLint("MissingPermission")
    private fun openCamera(cameraId: String, target: Surface) {
        manager.openCamera(
            cameraId,
            object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    if (stopped) {
                        camera.close()
                        return
                    }
                    device = camera
                    try {
                        camera.createCaptureSession(
                            listOf(target),
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(configured: CameraCaptureSession) {
                                    if (stopped) {
                                        configured.close()
                                        return
                                    }
                                    session = configured
                                    try {
                                        val request = camera.createCaptureRequest(
                                            CameraDevice.TEMPLATE_PREVIEW,
                                        ).apply { addTarget(target) }.build()
                                        configured.setRepeatingRequest(request, null, handler)
                                    } catch (_: CameraAccessException) {
                                        onError("No se pudo transmitir la imagen de la cámara.")
                                        closeCamera()
                                    } catch (_: IllegalStateException) {
                                        onError("La sesión de cámara terminó inesperadamente.")
                                        closeCamera()
                                    }
                                }

                                override fun onConfigureFailed(
                                    failed: CameraCaptureSession,
                                ) {
                                    failed.close()
                                    onError("No se pudo preparar la cámara para la transmisión.")
                                }
                            },
                            handler,
                        )
                    } catch (_: CameraAccessException) {
                        onError("No se pudo configurar la cámara.")
                        closeCamera()
                    } catch (_: IllegalStateException) {
                        onError("La cámara dejó de estar disponible.")
                        closeCamera()
                    }
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    if (device === camera) device = null
                    onError("La cámara se desconectó de la transmisión.")
                }

                override fun onError(camera: CameraDevice, errorCode: Int) {
                    camera.close()
                    if (device === camera) device = null
                    onError("Android no pudo iniciar la cámara (código $errorCode).")
                }
            },
            handler,
        )
    }

    private fun closeCamera() {
        session?.close()
        session = null
        device?.close()
        device = null
        surface?.release()
        surface = null
    }

    fun close() {
        if (stopped) return
        stopped = true
        closeCamera()
        thread.quitSafely()
    }
}
