package com.example.infusoryassignment.ui

import android.content.Context
import android.opengl.Matrix
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceView
import androidx.compose.runtime.*
import com.google.android.filament.*
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.*
import com.google.android.filament.utils.Utils
import org.json.JSONObject
import java.nio.ByteBuffer
import kotlin.math.tan

const val CAMERA_DISTANCE = 4f
const val FOV = 45.0

class Label(val entity: Int, val text: String)

class Model(val asset: FilamentAsset, val scene: Scene, val view: View,
            val camera: Camera, val cameraEntity: Int, val labels: List<Label>) {
    var yaw = 0f
    var pitch = 0f
    var zoom = 1f
    var x = 0
    var y = 0
    var size = 0
    var frame by mutableIntStateOf(0)   // Redraws the labels when it changes
}

/** One engine and one surface, shared by all models. Each model gets its own viewport. */
class ModelStage(private val context: Context, surface: SurfaceView) : Choreographer.FrameCallback {
    companion object { init { Utils.init() } }

    private val engine = Engine.create()
    private val renderer = engine.createRenderer()
    private val materials = UbershaderProvider(engine)
    private val loader = AssetLoader(engine, materials, EntityManager.get())
    private val resources = ResourceLoader(engine)
    private val sky = Skybox.Builder().color(0.05f, 0.05f, 0.07f, 1f).build(engine)
    private val ambient = IndirectLight.Builder()
        .irradiance(1, floatArrayOf(1f, 1f, 1f)).intensity(30_000f).build(engine)
    private val sun = EntityManager.get().create()
    private var swapChain: SwapChain? = null
    // Full-screen background, drawn first so removed or moved models leave nothing behind
    private val backScene = engine.createScene()
    private val backCameraEntity = EntityManager.get().create()
    private val backCamera = engine.createCamera(backCameraEntity)
    private val backView = engine.createView()
    private var surfaceHeight = 0
    private val uiHelper = UiHelper()
    val models = mutableListOf<Model>()
    var dirty = true

    init {
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .intensity(80_000f).direction(-0.3f, -1f, -0.8f).build(engine, sun)
        renderer.clearOptions = renderer.clearOptions.apply { clear = true }
        backScene.skybox = sky
        backView.scene = backScene
        backView.camera = backCamera
        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(s: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(s)
                dirty = true
            }
            override fun onDetachedFromSurface() {
                swapChain?.let { engine.destroySwapChain(it); engine.flushAndWait() }
                swapChain = null
            }
            override fun onResized(width: Int, height: Int) {
                surfaceHeight = height
                backView.viewport = Viewport(0, 0, width, height)
                dirty = true
            }
        }
        uiHelper.attachTo(surface)
    }

    fun load(path: String): Model? {
        val bytes = context.assets.open(path).use { it.readBytes() }
        val buffer = ByteBuffer.allocateDirect(bytes.size).put(bytes)
        buffer.flip()
        val asset = loader.createAsset(buffer) ?: return null
        resources.loadResources(asset)

        // Label text comes only from extras.prop. Read it before releasing source data.
        val labels = asset.entities.toList().mapNotNull { e ->
            val extras: String? = asset.getExtras(e)
            val text = extras?.let { runCatching { JSONObject(it).optString("prop") }.getOrNull() }
            if (text.isNullOrBlank()) null else Label(e, text)
        }
        asset.releaseSourceData()

        val scene = engine.createScene()
        scene.skybox = sky
        scene.indirectLight = ambient
        scene.addEntities(asset.entities)
        scene.addEntity(sun)

        val cameraEntity = EntityManager.get().create()
        val camera = engine.createCamera(cameraEntity)
        camera.setProjection(FOV, 1.0, 0.1, 100.0, Camera.Fov.VERTICAL)
        camera.lookAt(0.0, 0.0, CAMERA_DISTANCE.toDouble(), 0.0, 0.0, 0.0, 0.0, 1.0, 0.0)

        val view = engine.createView()
        view.scene = scene
        view.camera = camera
        view.antiAliasing = View.AntiAliasing.NONE
        view.setShadowingEnabled(false)

        return Model(asset, scene, view, camera, cameraEntity, labels).also {
            models.add(it)
            applyTransform(it)
        }
    }

    /** Centres the model, fits it to radius 1, then applies rotation and zoom. */
    fun applyTransform(model: Model) {
        val box = model.asset.boundingBox
        val c = box.center
        val s = model.zoom / box.halfExtent.maxOf { it }.coerceAtLeast(0.0001f)
        val m = FloatArray(16)
        Matrix.setIdentityM(m, 0)
        Matrix.rotateM(m, 0, model.pitch, 1f, 0f, 0f)
        Matrix.rotateM(m, 0, model.yaw, 0f, 1f, 0f)
        Matrix.scaleM(m, 0, s, s, s)
        Matrix.translateM(m, 0, -c[0], -c[1], -c[2])
        val tm = engine.transformManager
        tm.setTransform(tm.getInstance(model.asset.root), m)
        dirty = true
    }

    /** Node position projected to pixels inside a square container of the given size. */
    fun project(entity: Int, size: Int): FloatArray? {
        val tm = engine.transformManager
        val m = FloatArray(16)
        tm.getWorldTransform(tm.getInstance(entity), m)
        val depth = CAMERA_DISTANCE - m[14]
        if (depth <= 0.1f) return null
        val half = depth * tan(Math.toRadians(FOV / 2)).toFloat()
        return floatArrayOf((m[12] / half + 1) * size / 2, (1 - m[13] / half) * size / 2)
    }

    fun remove(model: Model) {
        if (!models.remove(model)) return
        engine.destroyView(model.view)
        engine.destroyScene(model.scene)
        engine.destroyCameraComponent(model.cameraEntity)
        EntityManager.get().destroy(model.cameraEntity)
        loader.destroyAsset(model.asset)
        dirty = true
    }

    fun start() = Choreographer.getInstance().postFrameCallback(this)
    fun stop() = Choreographer.getInstance().removeFrameCallback(this)

    override fun doFrame(frameTimeNanos: Long) {
        Choreographer.getInstance().postFrameCallback(this)
        var animating = false
        models.forEach { model ->
            val animator = model.asset.instance.animator
            if (animator.animationCount > 0) {
                val duration = animator.getAnimationDuration(0).coerceAtLeast(0.001f)
                animator.applyAnimation(0, (frameTimeNanos / 1e9 % duration).toFloat())
                animator.updateBoneMatrices()
                animating = true
            }
        }
        if (!dirty && !animating) return   // Nothing changed, so save the GPU
        val chain = swapChain ?: return
        if (!renderer.beginFrame(chain, frameTimeNanos)) return
        renderer.render(backView)
        models.forEach { model ->
            if (model.size <= 0) return@forEach
            model.view.viewport = Viewport(
                model.x, surfaceHeight - model.y - model.size, model.size, model.size)
            renderer.render(model.view)
        }
        renderer.endFrame()
        dirty = false
        models.forEach { if (it.labels.isNotEmpty()) it.frame++ }
    }

    fun destroy() {
        stop()
        models.toList().forEach { remove(it) }
        uiHelper.detach()
        engine.destroyRenderer(renderer)
        engine.destroyView(backView)
        engine.destroyScene(backScene)
        engine.destroyCameraComponent(backCameraEntity)
        EntityManager.get().destroy(backCameraEntity)
        resources.destroy()
        loader.destroy()
        materials.destroyMaterials()
        materials.destroy()
        engine.destroySkybox(sky)
        engine.destroyIndirectLight(ambient)
        engine.destroyEntity(sun)
        EntityManager.get().destroy(sun)
        engine.destroy()
    }
}
