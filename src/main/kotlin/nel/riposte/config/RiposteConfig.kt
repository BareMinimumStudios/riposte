package nel.riposte.config

import me.fzzyhmstrs.fzzy_config.config.Config
import me.fzzyhmstrs.fzzy_config.config.ConfigGroup
import me.fzzyhmstrs.fzzy_config.config.ConfigGroup.Pop
import me.fzzyhmstrs.fzzy_config.config.ConfigSection
import nel.riposte.Riposte
import net.minecraft.util.Identifier

class RiposteConfig : Config(Identifier.of(Riposte.MOD_ID, "main")) {
    enum class FinisherMode {
        GAUGE_METER, PARRY_COUNT
    }

    enum class FinisherTrigger {
        KICK_COMBO, NORMAL_PARRY, BOTH
    }

    enum class FinisherRestrictionMode {
        WHITELIST, BLACKLIST, DISABLED
    }

    @JvmField var parrySettingsGroup: ConfigGroup = ConfigGroup("parrySettings")
    @JvmField var parryWindowMs: Int = 175
    @JvmField var parryCooldownMs: Int = 10000
    @JvmField var parryKnockback: Double = 0.5
    @JvmField var allowParryWhileUsingItem: Boolean = false
    @JvmField var enableSuccessParryRecharge: Boolean = true
    @JvmField var globalParryCooldownRecharge: Double = 0.15

    @Pop
    @JvmField var enforceKnockback: Boolean = true

    @JvmField var parryAdaptionsGroup: ConfigGroup = ConfigGroup("parryAdaptions")
    @JvmField var hitstop: Boolean = true
    @JvmField var hitstopMs: Int = 45
    @JvmField var deflectProjectiles: Boolean = true
    @JvmField var kickCombo: Boolean = true
    @JvmField var kickComboKnockbackMultiplier: Double = 1.5
    @JvmField var kickComboWindowMs: Int = 550

    @Pop
    @JvmField var allowMultiParry: Boolean = false

    @JvmField var accessories: Accessories = Accessories()
    @JvmField var addons: Addons = Addons()

    class Accessories : ConfigSection() {
        @JvmField var ironGuard: IronGuard = IronGuard()
        @JvmField var leatherSocks: LeatherSocks = LeatherSocks()
        @JvmField var voidGuard: VoidGuard = VoidGuard()
        @JvmField var copperGuard: CopperGuard = CopperGuard()
        @JvmField var bloodlustfulRing: BloodlustfulRing = BloodlustfulRing()
        @JvmField var honorableCape: HonorableCape = HonorableCape()
        @JvmField var neuralLink: NeuralLink = NeuralLink()
        @JvmField var shulkerHeadPlate: ShulkerHeadPlate = ShulkerHeadPlate()

        class IronGuard : ConfigSection() {
            @JvmField var rechargeRate: Double = 3.0
            @JvmField var knockbackMultiplier: Double = 1.3
            @JvmField var invulnTimeTicks: Int = 20
        }

        class LeatherSocks : ConfigSection() {
            @JvmField var speedMultiplier: Double = 0.1
            @JvmField var speedDurationTicks: Int = 70
        }

        class VoidGuard : ConfigSection() {
            @JvmField var rechargeRate: Double = 5.0
            @JvmField var invulnTimeTicks: Int = 30
        }

        class CopperGuard : ConfigSection() {
            @JvmField var rechargeRate: Double = 5.0
            @JvmField var invulnTimeTicks: Int = 30
        }

        class BloodlustfulRing : ConfigSection() {
            @JvmField var windowMultiplier: Double = 2.0
            @JvmField var kickDamageMultiplier: Double = 1.6
            @JvmField var damageTakenMultiplier: Double = 1.5
        }

        class HonorableCape : ConfigSection() {
            @JvmField var cooldownCharge: Double = 0.25
            @JvmField var damageDealtMultiplier: Double = 1.1
        }

        class NeuralLink : ConfigSection() {
            @JvmField var rechargeMultiplier: Double = 2.0
            @JvmField var autoParryChance: Double = 0.5
        }

        class ShulkerHeadPlate : ConfigSection() {
            @JvmField var slotBonus: Int = 1
            @JvmField var attackSpeedBoost: Double = 0.2
            @JvmField var attackSpeedDurationTicks: Int = 20
        }
    }

    class Addons : ConfigSection() {
        @JvmField var finishers: Finishers = Finishers()
    }

    class Finishers : ConfigSection() {
        @JvmField var enableFinishers: Boolean = false
        @JvmField var enemyDamageFinisher: Boolean = false
        @JvmField var finisherMode: FinisherMode = FinisherMode.GAUGE_METER
        @JvmField var finisherFillOn: FinisherTrigger = FinisherTrigger.BOTH
        @JvmField var finisherFillOnParry: Float = 25.0f
        @JvmField var finisherFillOnKickCombo: Float = 25.0f
        @JvmField var finisherGaugeConsumptionPerSecond: Float = 10.0f
        @JvmField var finisherParryCountMax: Int = 8
        @JvmField var finisherTimeoutMs: Int = 6000
        @JvmField var finisherRewardEnabled: Boolean = true
        @JvmField var finisherHealthReturnPercent: Float = 10.0f
        @JvmField var finisherFoodReturnPercent: Float = 10.0f
        @JvmField var finisherAllowExecution: FinisherRestrictionMode = FinisherRestrictionMode.WHITELIST
        @JvmField var finisherHealthThresholdPercent: Float = 30.0f

        @JvmField var finisherWhitelistMobs: List<String> = listOf(
            "minecraft:zombie", "minecraft:zombie_villager", "minecraft:husk",
            "minecraft:skeleton", "minecraft:stray", "minecraft:drowned",
            "minecraft:pillager", "minecraft:vindicator", "minecraft:evoker",
            "minecraft:piglin", "minecraft:piglin_brute"
        )

        fun isFinisherAllowedFor(entityId: String): Boolean {
            return when (this.finisherAllowExecution) {
                FinisherRestrictionMode.WHITELIST -> this.finisherWhitelistMobs.contains(entityId)
                FinisherRestrictionMode.BLACKLIST -> !this.finisherWhitelistMobs.contains(entityId)
                FinisherRestrictionMode.DISABLED -> true
            }
        }

        fun isHealthEligible(currentHealthPercent: Float): Boolean {
            if (this.finisherMode == FinisherMode.GAUGE_METER) {
                return true
            }
            return currentHealthPercent <= this.finisherHealthThresholdPercent
        }
    }
}