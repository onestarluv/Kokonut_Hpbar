package kr.toxicity.healthbar.player

import kr.toxicity.healthbar.api.entity.HealthBarEntity
import kr.toxicity.healthbar.api.healthbar.HealthBar
import kr.toxicity.healthbar.api.event.HealthBarCreateEvent
import kr.toxicity.healthbar.api.healthbar.HealthBarUpdaterGroup
import kr.toxicity.healthbar.api.player.HealthBarPlayer
import kr.toxicity.healthbar.api.trigger.HealthBarTrigger
import kr.toxicity.healthbar.healthbar.HealthBarUpdaterGroupImpl
import kr.toxicity.healthbar.manager.ConfigManagerImpl
import kr.toxicity.healthbar.util.PLUGIN
import kr.toxicity.healthbar.util.asyncTaskTimer
import kr.toxicity.healthbar.util.call
import org.bukkit.entity.Player
import org.bukkit.metadata.FixedMetadataValue
import org.bukkit.potion.PotionEffectType
import java.util.*

class HealthBarPlayerImpl(
    private val player: Player
): HealthBarPlayer {
    private companion object {
        /** Kokonut_UI 가 체력바 설정을 끈 플레이어에게 다는 메타데이터 (PlayerSettings.Setting.MOB_HEALTH_BAR · PLAYER_HEALTH_BAR). */
        const val MOB_HEALTH_BAR_OFF = "kokonut_ui.health_bar_off"
        const val PLAYER_HEALTH_BAR_OFF = "kokonut_ui.player_health_bar_off"
        const val VISIBLE_PLAYER_BARS = "kokonut_hpbar.visible_player_bars"
    }
    override fun player(): Player = player
    override fun compareTo(other: HealthBarPlayer): Int = player.uniqueId.compareTo(other.player().uniqueId)

    private val updaterMap = HashMap<UUID, HealthBarUpdaterGroup>()
    private var visiblePlayerBars = emptySet<UUID>()
    private val task = asyncTaskTimer(1, 1) {
        synchronized(updaterMap) {
            updaterMap.values.removeIf {
                !it.update()
            }
            publishVisiblePlayerBars()
        }
    }

    init {
        PLUGIN.nms().inject(this)
    }

    override fun uninject() {
        task.cancel()
        clear()
        PLUGIN.nms().uninject(this)
    }

    override fun clear() {
        synchronized(updaterMap) {
            updaterMap.values.removeIf {
                it.remove()
                true
            }
            publishVisiblePlayerBars()
        }
    }

    override fun updaterMap(): MutableMap<UUID, HealthBarUpdaterGroup> = synchronized(updaterMap) {
        updaterMap
    }

    override fun showHealthBar(healthBar: HealthBar, trigger: HealthBarTrigger, entity: HealthBarEntity) {
        // 메인 메뉴 → 설정 → "몹 체력바" · "플레이어 체력바" 를 끈 플레이어
        val off = if (entity.entity() is Player) PLAYER_HEALTH_BAR_OFF else MOB_HEALTH_BAR_OFF
        if (player.hasMetadata(off)) return
        if (ConfigManagerImpl.blacklistEntityType().contains(entity.entity().type)) return
        entity.mob()?.let {
            if (it.configuration().blacklist()) return
        }
        val data = HealthBarCreateEvent(
            healthBar,
            trigger,
            this,
            entity
        ).addPredicate {
            !player.hasMetadata(off) && player.canSee(entity.entity())
        }.addPredicate {
            when {
                ConfigManagerImpl.disableToVehicleMob() && entity.entity().passengers.isNotEmpty() -> false
                ConfigManagerImpl.disableToInvulnerableMob() && entity.entity().isInvulnerable -> false
                ConfigManagerImpl.disableToInvisibleMob() && (entity.entity().isInvisible || entity.entity().hasPotionEffect(PotionEffectType.INVISIBILITY)) -> false
                !ConfigManagerImpl.showMeHealthBar() && player.uniqueId == entity.entity().uniqueId -> false
                else -> true
            }
        }.addPredicate {
            healthBar.condition().apply(it)
        }
        if (!data.check() || !data.call()) return
        synchronized(updaterMap) {
            updaterMap.computeIfAbsent(entity.entity().uniqueId) {
                HealthBarUpdaterGroupImpl(this, entity)
            }.addHealthBar(data)
            publishVisiblePlayerBars()
        }
    }

    private fun publishVisiblePlayerBars() {
        val visible = updaterMap.values.asSequence()
            .filter { group ->
                group.entity().entity() is Player && group.updaters().any { it.renderer().displays().isNotEmpty() }
            }
            .map { it.entity().entity().uniqueId }
            .toSet()
        if (visible == visiblePlayerBars) return
        visiblePlayerBars = visible
        if (visible.isEmpty()) {
            player.removeMetadata(VISIBLE_PLAYER_BARS, PLUGIN)
        } else {
            player.setMetadata(VISIBLE_PLAYER_BARS, FixedMetadataValue(PLUGIN, visible))
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as HealthBarPlayerImpl

        return player.uniqueId == other.player.uniqueId
    }

    override fun hashCode(): Int {
        return player.uniqueId.hashCode()
    }
}
