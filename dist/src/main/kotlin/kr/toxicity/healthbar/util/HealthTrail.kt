package kr.toxicity.healthbar.util

import org.bukkit.Bukkit
import org.bukkit.entity.LivingEntity
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * 피해 잔상(`listener: { class: health_trail }`): 맞으면 맞기 전 체력에서 멈춰 있다가 [HOLD_TICKS] 뒤
 * [DRAIN_TICKS] 동안 지금 체력까지 줄어든다. 몹마다 맞은 때를 기억해 지난 틱으로 길이를 정하므로
 * 보는 사람 수나 렌더 횟수와 상관없이 같은 속도로 줄어든다. 렌더 스레드(비동기)에서 불린다.
 */
object HealthTrail {
    private const val HOLD_TICKS = 12
    private const val DRAIN_TICKS = 16
    private const val FORGET_TICKS = 20 * 30

    private class State(
        val from: Double,     // 잔상이 줄어들기 시작하는 값 (맞기 전 체력 비율)
        val start: Int,       // 맞은 틱
        val health: Double,   // 마지막으로 본 체력 비율
        @Volatile var seen: Int,
    ) {
        fun value(now: Int): Double {
            val t = now - start - HOLD_TICKS
            if (t <= 0) return from
            if (t >= DRAIN_TICKS) return health
            return from - (from - health) * t / DRAIN_TICKS
        }
    }

    private val states = ConcurrentHashMap<UUID, State>()
    @Volatile private var lastSweep = 0

    fun value(entity: LivingEntity, maxHealth: Double): Double {
        val now = Bukkit.getCurrentTick()
        val health = (entity.health / maxHealth).coerceIn(0.0, 1.0)
        val state = states.compute(entity.uniqueId) { _, old ->
            when {
                // 처음 본 몹: 막 맞았으면 마지막 피해만큼 잔상을 둔다
                old == null -> {
                    val before = if (entity.noDamageTicks > 0) ((entity.health + entity.lastDamage) / maxHealth).coerceIn(health, 1.0) else health
                    State(before, now, health, now)
                }
                // 또 맞음: 지금 보이는 잔상 길이에서 다시 멈춘다
                health < old.health -> State(maxOf(old.value(now), old.health), now, health, now)
                // 회복: 잔상 없이 따라 올라간다
                health > old.health -> State(health, now, health, now)
                else -> old.also { it.seen = now }
            }
        }!!
        sweep(now)
        return state.value(now)
    }

    private fun sweep(now: Int) {
        if (now - lastSweep < FORGET_TICKS) return
        lastSweep = now
        states.entries.removeIf { now - it.value.seen > FORGET_TICKS }
    }
}
