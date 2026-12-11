package com.example.render3d

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLSurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.WarmAmber

class Viewport3DHandle {
    internal var renderer: HouseGLRenderer? = null
    internal var surfaceView: GLSurfaceView? = null

    fun capturePng(onCaptured: (Bitmap) -> Unit) {
        val r = renderer ?: return
        r.requestSnapshot(onCaptured)
        surfaceView?.requestRender()
    }
}

private fun supportsOpenGlEs2(context: Context): Boolean {
    return try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val glVersion = am?.deviceConfigurationInfo?.reqGlEsVersion ?: 0x20000
        glVersion >= 0x20000 || glVersion == 0
    } catch (_: Throwable) {
        true
    }
}

@Composable
fun House3DViewport(
    meshData: HouseMeshData,
    cameraController: CameraController,
    handle: Viewport3DHandle,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val glSupported = remember(context) { supportsOpenGlEs2(context) }

    var retryNonce by remember { mutableIntStateOf(0) }
    var isFirstFrameRendered by remember(retryNonce) { mutableStateOf(false) }
    var renderTimedOut by remember(retryNonce) { mutableStateOf(false) }
    var renderError by remember(retryNonce) {
        mutableStateOf<String?>(
            if (glSupported) null else "OpenGL ES 2.0 is unavailable on this device."
        )
    }

    val hasGeometry = meshData.triangleVertexCount > 0 || meshData.lineVertexCount > 0

    val renderer = remember(cameraController, retryNonce) {
        HouseGLRenderer(
            camera = cameraController,
            onFirstFrameRendered = {
                isFirstFrameRendered = true
                renderTimedOut = false
            },
            onRenderError = { err -> renderError = err }
        )
    }
    var glViewRef by remember(retryNonce) { mutableStateOf<GLSurfaceView?>(null) }

    LaunchedEffect(meshData, renderer) {
        if (hasGeometry) {
            renderer.updateMesh(meshData)
            glViewRef?.requestRender()
        }
    }

    LaunchedEffect(retryNonce, hasGeometry, isFirstFrameRendered, renderError) {
        if (hasGeometry && !isFirstFrameRendered && renderError == null) {
            kotlinx.coroutines.delay(6000L)
            if (!isFirstFrameRendered && renderError == null) {
                renderTimedOut = true
            }
        }
    }

    // Properly resume and pause GLSurfaceView across Activity lifecycle AND Compose tab switches
    DisposableEffect(lifecycleOwner, glViewRef) {
        val view = glViewRef
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> runCatching { view?.onResume() }
                Lifecycle.Event.ON_PAUSE -> runCatching { view?.onPause() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { view?.onPause() }
            if (handle.surfaceView === view) {
                handle.surfaceView = null
            }
        }
    }

    Box(
        modifier = modifier
            .background(Color(0xFFD6E8F8))
            .pointerInput(cameraController) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (kotlin.math.abs(zoom - 1f) > 0.005f) {
                        cameraController.onZoom(zoom)
                    }
                    if (pan.x != 0f || pan.y != 0f) {
                        cameraController.onDragRotate(pan.x, pan.y)
                    }
                }
            }
    ) {
        if (renderError == null && hasGeometry) {
            key(retryNonce) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        GLSurfaceView(ctx).apply {
                            try {
                                setEGLContextClientVersion(2)
                                setEGLConfigChooser(SafeEGLConfigChooser())
                                preserveEGLContextOnPause = true
                                setRenderer(renderer)
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                renderer.updateMesh(meshData)
                                glViewRef = this
                                handle.renderer = renderer
                                handle.surfaceView = this
                            } catch (t: Throwable) {
                                renderError = t.message ?: "Unable to start 3D graphics engine"
                            }
                        }
                    },
                    update = { view ->
                        handle.renderer = renderer
                        handle.surfaceView = view
                    }
                )
            }

            if (!isFirstFrameRendered) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFD6E8F8))
                ) {
                    Surface(
                        color = BlueprintNavy.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp)
                        ) {
                            CircularProgressIndicator(
                                color = WarmAmber,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = if (renderTimedOut) {
                                    "3D surface is taking longer than expected…"
                                } else {
                                    "Preparing 3D House View…"
                                },
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            if (renderTimedOut) {
                                Button(
                                    onClick = {
                                        renderTimedOut = false
                                        isFirstFrameRendered = false
                                        retryNonce++
                                    }
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("  Retry 3D Surface")
                                }
                            }
                        }
                    }
                }
            }
        } else if (renderError == null && !hasGeometry) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFD6E8F8))
            ) {
                Surface(
                    color = BlueprintNavy.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp)
                    ) {
                        CircularProgressIndicator(
                            color = WarmAmber,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "Building 3D Geometry…",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0F253D))
                    .padding(24.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    tonalElevation = 3.dp
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "3D Engine Recovery",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = renderError ?: "3D canvas failed to initialize.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = {
                                renderError = null
                                isFirstFrameRendered = false
                                retryNonce++
                            }
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("  Retry 3D View")
                        }
                    }
                }
            }
        }
    }
}
