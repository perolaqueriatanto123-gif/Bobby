package com.bobby.studio.ui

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
import android.os.Looper
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bobby.studio.data.RoomSceneRepository

@Composable
fun CameraLayerPreview(
    lensFacing: String,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var textureView by remember { mutableStateOf<TextureView?>(null) }
    var error by remember(lensFacing) { mutableStateOf<String?>(null) }

    AndroidView(
        factory = { viewContext ->
            TextureView(viewContext).also { textureView = it }
        },
        modifier = modifier,
    )

    if (lifecycleOwner != null) {
        DisposableEffect(textureView, lifecycleOwner, lensFacing) {
            val view = textureView
            if (view == null) {
                onDispose { }
            } else {
                val camera = CameraPreviewController(
                    context = context,
                    lensFacing = if (lensFacing == RoomSceneRepository.CAMERA_FRONT) {
                        CameraCharacteristics.LENS_FACING_FRONT
                    } else {
                        CameraCharacteristics.LENS_FACING_BACK
                    },
                    onError = { message ->
                        Handler(Looper.getMainLooper()).post { error = message }
                    },
                )
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> camera.start(view)
                        Lifecycle.Event.ON_STOP -> camera.stopPreview()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    camera.start(view)
                }
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    camera.close()
                }
            }
        }
    } else {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text("No se pudo acceder al ciclo de vida de la cámara.", color = Color.White)
        }
    }

    error?.let { message ->
        Box(modifier.background(Color(0xCC101012)), contentAlignment = Alignment.Center) {
            Text(message, color = Color.White)
        }
    }
}

private class CameraPreviewController(
    private val context: Context,
    private val lensFacing: Int,
    private val onError: (String) -> Unit,
) {
    private val cameraManager = context.getSystemService(CameraManager::class.java)
    private val handlerThread = HandlerThread("BobbyCameraPreview").apply { start() }
    private val handler = Handler(handlerThread.looper)
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var previewSurface: Surface? = null
    private var textureView: TextureView? = null
    private var closed = false

    fun start(view: TextureView) {
        if (closed) return
        textureView = view
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            onError("Concede permiso de cámara para mostrar esta fuente.")
            return
        }
        if (view.isAvailable) {
            openCamera(view)
        } else {
            view.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(
                    surface: SurfaceTexture,
                    width: Int,
                    height: Int,
                ) {
                    openCamera(view)
                }

                override fun onSurfaceTextureSizeChanged(
                    surface: SurfaceTexture,
                    width: Int,
                    height: Int,
                ) = Unit

                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                    stopPreview()
                    return true
                }

                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun openCamera(view: TextureView) {
        if (closed || cameraDevice != null) return
        try {
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.LENS_FACING) == lensFacing
            }
            if (cameraId == null) {
                onError("Este teléfono no tiene esa cámara.")
                return
            }
            cameraManager.openCamera(
                cameraId,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        if (closed) {
                            camera.close()
                            return
                        }
                        cameraDevice = camera
                        createPreviewSession(camera, view)
                    }

                    override fun onDisconnected(camera: CameraDevice) {
                        camera.close()
                        if (cameraDevice === camera) cameraDevice = null
                        onError("La cámara se desconectó.")
                    }

                    override fun onError(camera: CameraDevice, errorCode: Int) {
                        camera.close()
                        if (cameraDevice === camera) cameraDevice = null
                        onError("Android no pudo iniciar la cámara (código $errorCode).")
                    }
                },
                handler,
            )
        } catch (_: CameraAccessException) {
            onError("La cámara está ocupada o no se puede abrir.")
        } catch (_: SecurityException) {
            onError("Concede permiso de cámara para mostrar esta fuente.")
        }
    }

    private fun createPreviewSession(camera: CameraDevice, view: TextureView) {
        val texture = view.surfaceTexture ?: run {
            onError("La vista previa de la cámara no está disponible.")
            return
        }
        val width = view.width.coerceAtLeast(1)
        val height = view.height.coerceAtLeast(1)
        texture.setDefaultBufferSize(width, height)
        val surface = Surface(texture)
        previewSurface = surface
        try {
            camera.createCaptureSession(
                listOf(surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (closed) {
                            session.close()
                            return
                        }
                        captureSession = session
                        try {
                            val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                                .apply { addTarget(surface) }
                                .build()
                            session.setRepeatingRequest(request, null, handler)
                        } catch (_: CameraAccessException) {
                            onError("No se pudo iniciar la vista previa de la cámara.")
                            stopPreview()
                        } catch (_: IllegalStateException) {
                            onError("La sesión de cámara se cerró inesperadamente.")
                            stopPreview()
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        session.close()
                        onError("No se pudo preparar la vista previa de la cámara.")
                    }
                },
                handler,
            )
        } catch (_: CameraAccessException) {
            onError("No se pudo abrir la vista previa de la cámara.")
            stopPreview()
        } catch (_: IllegalStateException) {
            onError("La cámara ya no está disponible.")
            stopPreview()
        }
    }

    fun stopPreview() {
        captureSession?.close()
        captureSession = null
        cameraDevice?.close()
        cameraDevice = null
        previewSurface?.release()
        previewSurface = null
        textureView?.surfaceTextureListener = null
    }

    fun close() {
        if (closed) return
        closed = true
        stopPreview()
        handlerThread.quitSafely()
    }
}
