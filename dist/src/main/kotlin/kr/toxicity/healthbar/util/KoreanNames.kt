package kr.toxicity.healthbar.util

import org.bukkit.entity.Entity
import org.bukkit.entity.EntityType
import org.bukkit.entity.Player
import java.nio.charset.StandardCharsets

/**
 * 체력바 이름: 이름표가 없는 바닐라 몹은 한국어 이름(`entity_names_ko.properties`, 26.3 ko_kr.json 에서 뽑음),
 * 플레이어와 이름이 붙은 몹(미스틱몹 포함)은 원래 이름 그대로.
 */
object KoreanNames {
    private val names: Map<String, String> by lazy {
        PLUGIN.getResource("entity_names_ko.properties")?.use { stream ->
            stream.reader(StandardCharsets.UTF_8).readLines()
                .filter { it.isNotBlank() && !it.startsWith("#") && '=' in it }
                .associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }
        } ?: emptyMap()
    }

    fun of(type: EntityType): String? = runCatching { names[type.key.key] }.getOrNull()

    fun nameOf(entity: Entity): String {
        if (entity is Player || entity.customName() != null) return entity.name
        return of(entity.type) ?: entity.name
    }
}
