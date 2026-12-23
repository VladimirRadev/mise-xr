package com.vladimirradev.potlight.content

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.LoadType
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.ObjectAudioComponent
import com.pico.spatial.core.ecs.ParticleComponent
import com.pico.spatial.core.ecs.PointLightComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.audio.AudioPlayerController
import com.pico.spatial.core.ecs.particle.ParticleBlendingMode
import com.pico.spatial.core.ecs.particle.ParticleColorVaryingProperty
import com.pico.spatial.core.ecs.particle.ParticleEmissionLocation
import com.pico.spatial.core.ecs.particle.ParticleEmissionSpace
import com.pico.spatial.core.ecs.particle.ParticleEmitterShape
import com.pico.spatial.core.ecs.particle.ParticleEmitterShapeType
import com.pico.spatial.core.ecs.particle.ParticleFloatVaryingProperty
import com.pico.spatial.core.ecs.particle.ParticleVaryingPropertyType
import com.pico.spatial.core.ecs.resource.AudioResource
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Int3
import com.pico.spatial.core.math.Vector3
import com.vladimirradev.potlight.core.Point
import com.vladimirradev.potlight.core.TimerState
import com.vladimirradev.potlight.core.TimerView
import com.vladimirradev.potlight.core.liquid
import com.vladimirradev.potlight.core.yawTo
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val GLASS_M = 0.086f
private const val LIQUID_M = 0.077f
/** The middle of the ball above the point the timer stands on: the copper foot lifts it a little. */
private const val MIDDLE_M = GLASS_M + 0.008f

/** Meshes, materials and the chime shared by every timer; they live as long as the app. */
private object GlassKit {
    val colors = mapOf(
        TimerState.RUNNING to Color4(0.01f, 0.46f, 0.36f, 1f),
        TimerState.WARNING to Color4(1f, 0.30f, 0.01f, 1f),
        TimerState.PAUSED to Color4(0.50f, 0.58f, 0.70f, 1f),
        TimerState.DONE to Color4(1f, 0.05f, 0.03f, 1f),
    )
    val ball = MeshResource.createSphere(GLASS_M).keep()
    val foot = ring(0.040f, 0.008f)
    val bubble = MeshResource.createSphere(0.009f).keep()
    // Marks at a quarter, half and three quarters of the height, as on a measuring glass.
    val marks = listOf(0.25f, 0.5f, 0.75f).map { h ->
        val y = GLASS_M * (2 * h - 1)
        y to ring(sqrt(GLASS_M * GLASS_M - y * y), if (h == 0.5f) 0.0015f else 0.0010f)
    }
    val haloMesh = MeshResource.createPlane(0.48f, 0.48f, 0f).keep()
    val spot = TextureResource.create(softSpot()).also { it.toGlobal() }

    val copper = lit(Color4(0.85f, 0.42f, 0.20f, 1f), glow = 0.1f, metallic = 1f)
    val mark = UnlitMaterial.create(BlendingMode.FADE).apply { setBaseColor(Color4(1f, 1f, 1f, 0.55f)); setOpacity(0.55f); toGlobal() }
    val foam = lit(Color4(1f, 0.86f, 0.66f, 1f), glow = 0.5f, blending = BlendingMode.TRANSPARENT, opacity = 0.75f)
    val liquids = colors.mapValues { (_, c) -> lit(c, glow = 0.45f) }
    val glass = colors.mapValues { (state, c) ->
        // An empty, done glass glows red itself; otherwise it is nearly clear and only its highlights show.
        val done = state == TimerState.DONE
        lit(if (done) c else Color4(0.9f, 1f, 1f, 1f), glow = if (done) 0.8f else 0.02f, blending = BlendingMode.TRANSPARENT, opacity = if (done) 0.6f else 0.16f)
    }
    val halos = colors.mapValues { (_, c) ->
        // Additive light has no opacity, so it vanishes over passthrough; a soft veil of the colour does not.
        UnlitMaterial.create(BlendingMode.FADE).apply {
            setBaseColor(Color4(c.red, c.green, c.blue, 0.5f))
            setOpacity(0.5f)
            setBaseColorTexture(spot)
            setDepthWrite(false)
            toGlobal()
        }
    }

    // A failed load must not crash the kitchen: the timer then rings as a system beep.
    // toGlobal(): else the chime is released with the first timer that played it, and the next "Done!" crashes the app.
    val chime: AudioResource? by lazy {
        runCatching { AudioResource.load("chime", "asset://audio/chime.wav", LoadType.FROM_ASSETS).also { it.toGlobal() } }.getOrNull()?.takeIf { it.valid }
    }

    // toGlobal(): a swapped-out resource must outlive its last user, or switching back to it would crash.
    private fun MeshResource.keep() = also { it.toGlobal() }

    /** The SDK wants the outer and the inner edge of a ring, not the thickness of its tube. */
    private fun ring(radius: Float, tube: Float) = MeshResource.createTorus(radius + tube, radius - tube).keep()

    private fun lit(c: Color4, glow: Float, metallic: Float = 0f, blending: BlendingMode = BlendingMode.OPAQUE, opacity: Float = 1f): Material =
        PhysicallyBasedMaterial.create(blending).apply {
            setBaseColor(c)
            setMetallic(metallic)
            setRoughness(0.12f)
            setEmissiveColor(Color4(c.red * glow, c.green * glow, c.blue * glow, 1f))
            setOpacity(opacity)
            toGlobal()
        }

    /** A white spot that fades to nothing, for the glow, the bubbles and the steam. */
    private fun softSpot(size: Int = 128): Bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
        val r = size / 2f
        val fade = RadialGradient(r, r, r, intArrayOf(-0x1, 0x66FFFFFF, 0x00FFFFFF), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        Canvas(it).drawCircle(r, r, r, Paint().apply { shader = fade })
    }
}

/**
 * One timer as a glass ball of glowing liquid. The liquid sinks as the time runs out, boils in the last ten seconds and
 * is steam when the time is up, so the glass can be read without its colour. The chime plays from the ball itself.
 */
class GlassTimer(labelHeight: Float) {
    /** Stands on the point the cook chose, faces the cook. */
    val root = Entity()

    /** Takes the taps and the drags. */
    val ball = Entity().apply {
        components.set(InteractableComponent())
        // Wider than the glass: a wet hand need not aim.
        components.set(CollisionComponent(listOf(ShapeResource.createSphere(GLASS_M * 1.2f)), PhysicsMaterialResource()))
        components.set(HoverEffectComponent())
        components.set(ObjectAudioComponent())
    }
    /** The panel hangs on its middle, so half its height keeps its lower edge just above the glass. */
    val label = at(0f, MIDDLE_M + GLASS_M + 0.012f + labelHeight / 2, 0.02f)

    private val body = at(0f, MIDDLE_M, 0f)
    private val liquidMesh = MeshResource.createWithMeshModel(liquidModel(1f), name = "liquid")
    private val liquid = Entity()
    private val halo = at(0f, 0f, -0.10f)
    private val light = at(-0.15f, 0.22f, 0.3f).apply { components.set(PointLightComponent(Color4(1f, 0.95f, 0.88f, 1f), 120f, 1.6f)) }
    private val bubbles = List(BUBBLES) { Entity().apply { components.set(ModelComponent(GlassKit.bubble, GlassKit.foam)); enabled = false } }
    /** Thin, because it rises over the word "Done!". */
    private val steam = particles(size = 0.09f, speed = 0.13f, life = 2.0f, rate = 40f, alpha = 0.20f, width = 0.05f)

    private var playing: AudioPlayerController? = null
    private var state: TimerState? = null
    private var level = 1f
    private var shownAt: Point? = null
    private var touch = 0f

    init {
        root.enabled = false // until its first frame it would stand on the floor at the cook's feet
        val foot = at(0f, 0.008f, 0f).apply { components.set(ModelComponent(GlassKit.foot, GlassKit.copper)) }
        for (e in listOf(foot, body, light, label)) root.addChild(e)
        for ((y, mesh) in GlassKit.marks) body.addChild(at(0f, y, 0f).apply { components.set(ModelComponent(mesh, GlassKit.mark)) })
        for (e in listOf(ball, liquid, halo)) body.addChild(e)
        bubbles.forEach(body::addChild)
        // In front of the label: the panel would cut every puff that crosses its plane.
        body.addChild(at(0f, GLASS_M * 0.8f, 0.08f).apply { components.set(steam) })
    }

    /** The glass gives way under a tap, so the cook sees that it was felt. */
    fun touched() {
        touch = 1f
    }

    /** Called every frame: glides to [place], turns to the cook's [eye] and shows [t]; [s] is a clock in seconds. */
    fun frame(t: TimerView, place: Point, eye: Point, s: Float) {
        if (shownAt == null) root.enabled = true
        val from = shownAt ?: place
        val now = Point(from.x + (place.x - from.x) * GLIDE, from.y + (place.y - from.y) * GLIDE, from.z + (place.z - from.z) * GLIDE)
        shownAt = now
        touch *= 0.88f
        val size = (if (t.ringing) 1f + 0.10f * sin(s * 7f) else 1f) * (1f - 0.2f * touch)
        root.components.set(TransformComponent(vec(now), EulerAngles(0f, yawTo(now, eye), 0f), Vector3(size, size, size)))

        if (state != t.state) {
            ball.components.set(ModelComponent(GlassKit.ball, GlassKit.glass.getValue(t.state)))
            halo.components.set(ModelComponent(GlassKit.haloMesh, GlassKit.halos.getValue(t.state)))
            liquid.components.set(ModelComponent(liquidMesh, GlassKit.liquids.getValue(t.state)))
            liquid.enabled = t.state != TimerState.DONE
            steam.isEmitting = t.state == TimerState.DONE
            state = t.state
        }
        bubbles.forEachIndexed { i, bubble -> boil(bubble, i, t.boiling, s) }
        if (abs(level - t.progress) > 0.004f) {
            liquidMesh.replaceWithMeshModel(liquidModel(t.progress))
            level = t.progress
        }
        // A ball of liquid tilted around its middle sloshes without a new mesh.
        val slosh = when { t.boiling -> 7f; t.state == TimerState.PAUSED -> 0f; else -> 1.5f }
        val pace = if (t.boiling) 9f else 1.7f
        liquid.components.set(TransformComponent(Vector3(0f, 0f, 0f), EulerAngles(slosh * sin(s * pace), 0f, slosh * sin(s * pace * 1.3f + 1f)), Vector3(1f, 1f, 1f)))
    }

    /** Bubble [i] climbs from the liquid to the top of the glass, grows on its way and starts again. */
    private fun boil(bubble: Entity, i: Int, boiling: Boolean, s: Float) {
        if (bubble.enabled != boiling) bubble.enabled = boiling
        if (!boiling) return
        val way = (s * (1.1f + 0.13f * (i % 4)) + i * 0.37f) % 1f
        val turn = i * 2.4f // the golden angle spreads them evenly
        val y = (2 * level - 1) + (2 - 2 * level) * way // -1 at the bottom of the ball, 1 at the top
        val out = sqrt(1f - y * y) * LIQUID_M * (0.25f + 0.55f * (i % 3) / 2)
        val size = 0.5f + 0.9f * way * (1f - 0.25f * (i % 3))
        bubble.components.set(TransformComponent(Vector3(out * cos(turn), LIQUID_M * y * 0.9f, out * sin(turn)), EulerAngles(0f, 0f, 0f), Vector3(size, size, size)))
    }

    /** Plays the chime from the ball, so the sound comes from the pot it stands at. */
    fun chime() {
        // Each play returns a controller that must be closed; a failed one is invalid, not null.
        playing?.close()
        playing = GlassKit.chime?.let { ball.playAudio(it) }?.takeIf { it.valid }
        if (playing == null) Kitchen.beep()
    }

    fun release() {
        playing?.close()
        root.destroy(true)
        liquidMesh.close()
    }

    private companion object {
        const val GLIDE = 0.25f
        const val BUBBLES = 18
    }
}

fun vec(p: Point) = Vector3(p.x, p.y, p.z)

private fun at(x: Float, y: Float, z: Float) = Entity().apply { components.set(TransformComponent().apply { position = Vector3(x, y, z) }) }

private fun liquidModel(level: Float): MeshModel {
    val shape = liquid(LIQUID_M, level)
    return MeshModel(shape.points.map(::vec), shape.triangles, shape.normals.map(::vec))
}

private fun particles(size: Float, speed: Float, life: Float, rate: Float, alpha: Float, width: Float) =
    ParticleComponent().apply {
        isEmitting = false
        isLoop = true
        emitterShape = ParticleEmitterShape(
            type = ParticleEmitterShapeType.SPHERE,
            size = Vector3(width, width, width),
            emissionLocation = ParticleEmissionLocation.VOLUME,
            vertexCount = Int3(1, 1, 1),
            emissionSpace = ParticleEmissionSpace.WORLD, // straight up, however the timer is turned
            emissionDirection = Vector3(0f, 1f, 0f),
            radialSpan = 360f,
            torusInnerRadius = 0f,
        )
        birthRateFull = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.CONSTANT, rate, rate)
        mainSimulation.apply {
            startColor = ParticleColorVaryingProperty(ParticleVaryingPropertyType.CONSTANT, Color4(1f, 1f, 1f, alpha))
            startSize = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, size * 0.6f, size * 1.4f)
            startSpeed = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, speed * 0.7f, speed * 1.3f)
            lifetime = ParticleFloatVaryingProperty(ParticleVaryingPropertyType.RANDOM, life * 0.7f, life * 1.2f)
            emitSpreadingAngle = 8f
            material.blendingMode = ParticleBlendingMode.ALPHA
            material.baseColorMap = GlassKit.spot
        }
    }
