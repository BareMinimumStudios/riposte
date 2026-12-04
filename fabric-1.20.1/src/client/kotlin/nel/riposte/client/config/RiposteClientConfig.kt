package nel.riposte.client.config

import me.fzzyhmstrs.fzzy_config.config.Config
import me.fzzyhmstrs.fzzy_config.config.ConfigGroup
import me.fzzyhmstrs.fzzy_config.config.ConfigGroup.Pop
import me.fzzyhmstrs.fzzy_config.config.ConfigSection
import net.minecraft.util.Identifier

class RiposteClientConfig : Config(Identifier("riposte", "client")) {
    enum class ExecutionMode {
        KEYBIND, CAMERA
    }

    enum class IconMode {
        STATIC, DYNAMIC
    }

    enum class FlashType {
        WHITE, BLACK
    }

    enum class AnchorPoint {
        TOP_LEFT, TOP_CENTER, TOP_RIGHT,
        CENTER_LEFT, CENTER, CENTER_RIGHT,
        BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT
    }

    enum class AnimationMaskingMode {
        OFF, FULL, PARTIAL
    }

    @JvmField var parryActivation: ExecutionMode = ExecutionMode.KEYBIND
    @JvmField var firstPersonAnimations: Boolean = true
    @JvmField var showParryArms: Boolean = true

    @JvmField var iconCooldownGroup: ConfigGroup = ConfigGroup("iconCooldown")
    @JvmField var showCooldownHud: Boolean = true
    @JvmField var iconAnchor: AnchorPoint = AnchorPoint.BOTTOM_CENTER
    @JvmField var iconMode: IconMode = IconMode.STATIC
    @JvmField var xOffset: Int = 100
    @JvmField var yOffset: Int = -12
    @JvmField var iconScale: Float = 1.1f

    @Pop
    @JvmField var playCooldownSound: Boolean = true

    @JvmField var cameraControlGroup: ConfigGroup = ConfigGroup("cameraControl")
    @JvmField var cameraShake: Boolean = true
    @JvmField var shakeIntensity: Float = 1.001f
    @JvmField var cameraWalkAmplitude: Float = 0.1f

    @Pop
    @JvmField var cameraPushback: Float = 0.0f

    @JvmField var cameraRecoilGroup: ConfigGroup = ConfigGroup("cameraRecoil")
    @JvmField var cameraRecoil: Boolean = true
    @JvmField var recoilIntensity: Float = 70.5f
    @JvmField var recoilDurationMs: Int = 750

    @Pop
    @JvmField var parryFallCameraFlow: Boolean = true

    @JvmField var fovSettingsGroup: ConfigGroup = ConfigGroup("fovSettings")
    @JvmField var fovChange: Boolean = true
    @JvmField var fovZoom: Double = 30.0

    @Pop
    @JvmField var fovDurationMs: Int = 1900

    @JvmField var lethalParryShader: Boolean = true
    @JvmField var lethalShaderDurationMs: Int = 100

    @JvmField var flashScreenGroup: ConfigGroup = ConfigGroup("flashScreen")
    @JvmField var screenFlash: Boolean = true
    @JvmField var screenFlashType: FlashType = FlashType.WHITE

    @Pop
    @JvmField var screenFlashDurationMs: Int = 250

    @JvmField var particles: Particles = Particles()
    @JvmField var addons: Addons = Addons()

    class Particles : ConfigSection() {
        @JvmField var parryFallParticle: Boolean = true
        @JvmField var particleNormal: Boolean = true
        @JvmField var normalParticleCount: Int = 25
        @JvmField var normalParticleVelocity: Double = 0.65
        @JvmField var particleHeavy: Boolean = true
        @JvmField var heavyParticleCount: Int = 30
        @JvmField var heavyParticleVelocity: Double = 3.5
    }

    class Addons : ConfigSection() {
        @JvmField var finishers: Finishers = Finishers()
        @JvmField var experimental: Experimental = Experimental()
    }

    class Finishers : ConfigSection() {
        @JvmField var contextualButtonPromptSize: Float = 0.025f
        @JvmField var contextualButtonPromptTextScale: Float = 1.0f
        @JvmField var cameraLock: Boolean = true
        @JvmField var cameraCenterPanningDurationMs: Long = 300
    }

    class Experimental : ConfigSection() {
        @JvmField var animationMasking: AnimationMaskingMode = AnimationMaskingMode.FULL
    }
}