package kr.toxicity.healthbar.healthbar

import kr.toxicity.healthbar.api.healthbar.GroupIndex
import kr.toxicity.healthbar.api.event.HealthBarCreateEvent
import kr.toxicity.healthbar.api.component.PixelComponent
import kr.toxicity.healthbar.api.layout.LayoutGroup
import kr.toxicity.healthbar.layout.LayoutGroupImpl
import kr.toxicity.healthbar.api.nms.PacketBundler
import kr.toxicity.healthbar.api.nms.VirtualTextDisplay
import kr.toxicity.healthbar.api.renderer.ImageRenderer
import kr.toxicity.healthbar.api.renderer.PixelRenderer
import kr.toxicity.healthbar.util.*
import org.bukkit.Location

class RenderedLayout(group: LayoutGroup, pair: HealthBarCreateEvent) {
    val group = group.group()
    private val centerInGroup = (group as? LayoutGroupImpl)?.centerInGroup == true
    private val groupX = group.images().firstOrNull()?.groupX() ?: group.texts().firstOrNull()?.groupX() ?: 0
    val images = group.images().map {
        it.createImageRenderer(pair)
    }.toMutableList()
    val texts = group.texts().map {
        it.createRenderer(pair)
    }.toMutableList()

    fun createPool(data: HealthBarCreateEvent, indexes: Map<String, GroupIndex>) = RenderedEntityPool(data, indexes)

    fun canRenderAny() = images.any { it.canRender() } || texts.any { it.canRender() }

    /** Pixel shift that centres this member when [total] members of its group render this tick. */
    fun groupShift(total: Int) = if (centerInGroup && total > 1) -(total - 1) * groupX / 2 else 0

    inner class RenderedEntityPool(
        private val data: HealthBarCreateEvent,
        private val indexes: Map<String, GroupIndex>
    ) {
        private val entities = (images.map {
            RenderedEntity(it)
        } + texts.map {
            RenderedEntity(it)
        }).toMutableList()

        fun displays() = entities.mapNotNull {
            it.entity
        }

        var max = 0

        fun update(bundler: PacketBundler, totals: Map<String, Int>): Boolean {
            entities.removeIf {
                if (it.hasNext()) return@removeIf false
                it.remove(bundler)
                true
            }
            val imageMap = entities.filter {
                it.canBeRendered(bundler)
            }
            if (imageMap.isEmpty()) return false
            val count = group?.let { s ->
                indexes[s]
            }?.next() ?: 0
            max = 0
            val shift = groupShift(group?.let { totals[it] } ?: 0)
            imageMap.forEach {
                it.update(count, shift)
            }
            return true
        }

        fun create(loc: Location, max: Int, bundler: PacketBundler) {
            val imageMap = entities.filter {
                it.canBeRendered(bundler)
            }
            imageMap.forEach {
                it.create(max, loc, bundler)
            }
        }

        fun remove(bundler: PacketBundler) {
            entities.forEach {
                it.remove(bundler)
            }
        }

        private inner class RenderedEntity(
            private val renderer: PixelRenderer
        ) {
            var entity: VirtualTextDisplay? = null
            var comp = EMPTY_PIXEL_COMPONENT

            fun remove(bundler: PacketBundler) {
                entity?.remove(bundler)
            }

            fun canBeRendered(bundler: PacketBundler): Boolean {
                val result = renderer.canRender()
                if (!result) {
                    remove(bundler)
                    entity = null
                }
                return result
            }

            fun hasNext() = renderer.hasNext()

            fun create(max: Int, loc: Location, bundler: PacketBundler) {
                val length = comp.pixel + comp.component.width
                val finalComp = comp.pixel.toSpaceComponent() + comp.component + (-length + max).toSpaceComponent() + NEW_LAYER
                entity = entity?.apply {
                    teleport(loc)
                    text(finalComp.component.build())
                    update(bundler)
                } ?: data.createEntity(loc, finalComp, renderer.layer()).apply {
                    spawn(bundler)
                }
            }

            fun update(count: Int, shift: Int) {
                comp = renderer.render(count).let { PixelComponent(it.pixel + shift, it.component) }
                val length = comp.pixel + comp.component.width
                if (renderer is ImageRenderer && renderer.isBackground && max < length) max = length
            }
        }
    }
}
