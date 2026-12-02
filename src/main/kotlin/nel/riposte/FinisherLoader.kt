package nel.riposte

import com.google.gson.GsonBuilder
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener
import net.minecraft.entity.LivingEntity
import net.minecraft.resource.ResourceManager
import net.minecraft.resource.SinglePreparationResourceReloader
import net.minecraft.util.Identifier
import net.minecraft.util.profiler.Profiler
import java.util.Locale

class FinisherLoader :
    SinglePreparationResourceReloader<Map<String, FinisherDefinition>>(),
    IdentifiableResourceReloadListener {

    override fun getFabricId(): Identifier = Identifier.of(Riposte.MOD_ID, "finisher_loader")

    override fun prepare(manager: ResourceManager, profiler: Profiler): Map<String, FinisherDefinition> {
        val definitions = mutableMapOf<String, FinisherDefinition>()
        val resources = manager.findResources("finishers") { it.path.endsWith(".json") }
        for ((path, resource) in resources.toSortedMap()) {
            try {
                val definition = resource.reader.use { gson.fromJson(it, FinisherDefinition::class.java) }
                val id = definition?.id
                if (id == null || Identifier.tryParse(id) == null || definition.animation_id.isNullOrBlank()
                    || definition.target_size?.uppercase(Locale.ROOT) !in sizes
                    || definition.total_duration_ticks <= 0
                ) {
                    Riposte.LOGGER.warn("Ignoring invalid finisher definition {}", path)
                    continue
                }
                if (definitions.putIfAbsent(id, definition) != null) {
                    Riposte.LOGGER.warn("Ignoring finisher {} with duplicate ID {}", path, id)
                }
            } catch (exception: Exception) {
                Riposte.LOGGER.error("Failed to load finisher {}", path, exception)
            }
        }
        return definitions.toMap()
    }

    override fun apply(
        prepared: Map<String, FinisherDefinition>,
        manager: ResourceManager,
        profiler: Profiler,
    ) {
        registry = prepared
        Riposte.LOGGER.info("Loaded {} data-driven finishers", prepared.size)
    }

    companion object {
        private val gson = GsonBuilder().setLenient().create()
        private val sizes = TargetSize.entries.map { it.name }.toSet()

        @Volatile
        private var registry: Map<String, FinisherDefinition> = emptyMap()

        @JvmStatic
        fun evaluateSize(entity: LivingEntity): String {
            val height = entity.height
            val width = entity.width
            return when {
                height < 0.9f || (width > 1.2f && height < 1.2f) -> TargetSize.SMALL.name
                height > 2.3f || width > 1.4f -> TargetSize.LARGE.name
                else -> TargetSize.MEDIUM.name
            }
        }

        @JvmStatic
        fun getValidFinisher(target: LivingEntity, hasWeapon: Boolean): FinisherDefinition? {
            val targetSize = evaluateSize(target)
            val weapon = if (hasWeapon) "WEAPON" else "FIST"
            return registry.values.filter { definition ->
                val size = definition.target_size
                val requirement = definition.weapon_requirement
                (size.equals(targetSize, true) || size.equals("ALL", true))
                    && (!definition.requires_grounded || target.isOnGround)
                    && (requirement == null || requirement.equals("ANY", true) || requirement.equals(weapon, true))
            }.randomOrNull()
        }

        @JvmStatic
        fun getFinisherById(id: String?): FinisherDefinition? = registry[id]
    }
}
