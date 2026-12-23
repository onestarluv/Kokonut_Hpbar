package kr.toxicity.healthbar.manager

import kr.toxicity.healthbar.api.compatibility.MythicActiveMob
import kr.toxicity.healthbar.api.event.HealthBarCreateEvent
import kr.toxicity.healthbar.api.manager.PlaceholderManager
import kr.toxicity.healthbar.api.placeholder.PlaceholderContainer
import kr.toxicity.healthbar.pack.PackResource
import kr.toxicity.healthbar.util.ATTRIBUTE_MAX_HEALTH
import kr.toxicity.healthbar.util.KoreanNames
import kr.toxicity.healthbar.util.PlayerBarName
import kr.toxicity.healthbar.util.armor
import kr.toxicity.healthbar.util.placeholder
import kr.toxicity.healthbar.util.warn
import org.bukkit.Bukkit
import org.bukkit.NamespacedKey
import org.bukkit.Registry
import org.bukkit.entity.Player
import java.util.function.Function

object PlaceholderManagerImpl : PlaceholderManager, BetterHealthBerManager {

    override fun start() {
        PlaceholderContainer.NUMBER.run {
            addPlaceholder("health") { e: HealthBarCreateEvent ->
                e.entity.entity().health
            }
            addPlaceholder("max_health") { e: HealthBarCreateEvent ->
                e.entity.entity().getAttribute(ATTRIBUTE_MAX_HEALTH)!!.value
            }
            addPlaceholder("health_percentage") { e: HealthBarCreateEvent ->
                e.entity.entity().health / e.entity.entity().getAttribute(ATTRIBUTE_MAX_HEALTH)!!.value
            }
            addPlaceholder("absorption") { e: HealthBarCreateEvent ->
                e.entity.entity().absorptionAmount
            }
            addPlaceholder("armor") { e: HealthBarCreateEvent ->
                e.entity.entity().armor
            }
            addPlaceholder("potion_effect_count") { e: HealthBarCreateEvent ->
                e.entity.entity().activePotionEffects.size
            }
        }
        PlaceholderContainer.STRING.run {
            addPlaceholder("entity_type") { e: HealthBarCreateEvent ->
                e.entity.entity().type.toString().lowercase()
            }
            addPlaceholder("entity_name") { e: HealthBarCreateEvent ->
                val entity = e.entity.entity()
                if (entity is Player && hasCore()) {
                    PlayerBarName.nickname(entity)
                } else {
                    KoreanNames.nameOf(entity)
                }
            }
            addPlaceholder("entity_title") { e: HealthBarCreateEvent -> titleOf(e) }
        }
        PlaceholderContainer.BOOL.run {
            addPlaceholder("has_potion_effect", placeholder(1) {
                Registry.EFFECT.get(NamespacedKey.minecraft(it[0]))?.let { type ->
                    Function { pair: HealthBarCreateEvent ->
                        pair.entity.entity().hasPotionEffect(type)
                    }
                } ?: run {
                    warn("Unable to find this potion effect: ${it[0]}")
                    Function { _: HealthBarCreateEvent ->
                        false
                    }
                }
            })
            addPlaceholder("is_player") { e: HealthBarCreateEvent ->
                e.entity.entity() is Player
            }
            addPlaceholder("has_title") { e: HealthBarCreateEvent -> titleOf(e).isNotEmpty() }
            addPlaceholder("is_mythic_mob") { e: HealthBarCreateEvent ->
                e.entity.mob() is MythicActiveMob
            }
            addPlaceholder("is_vanilla_mob") { e: HealthBarCreateEvent ->
                e.entity.mob() == null
            }
        }
    }

    private fun hasCore() = Bukkit.getPluginManager().isPluginEnabled("Kokonut-Core")

    private fun titleOf(e: HealthBarCreateEvent): String {
        val entity = e.entity.entity()
        return if (entity is Player && hasCore()) PlayerBarName.title(entity) else ""
    }

    override fun reload(resource: PackResource) {

    }
}
