package kr.toxicity.healthbar.layout

import com.google.gson.JsonArray
import kr.toxicity.healthbar.api.component.PixelComponent
import kr.toxicity.healthbar.api.component.WidthComponent
import kr.toxicity.healthbar.api.event.HealthBarCreateEvent
import kr.toxicity.healthbar.api.layout.TextLayout
import kr.toxicity.healthbar.api.placeholder.PlaceholderContainer
import kr.toxicity.healthbar.api.placeholder.PlaceholderOption
import kr.toxicity.healthbar.api.renderer.TextRenderer
import kr.toxicity.healthbar.api.text.TextAlign
import kr.toxicity.healthbar.data.BitmapData
import kr.toxicity.healthbar.manager.EncodeManager
import kr.toxicity.healthbar.manager.TextManagerImpl
import kr.toxicity.healthbar.pack.PackResource
import kr.toxicity.healthbar.util.*
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.configuration.ConfigurationSection
import java.awt.image.BufferedImage
import java.util.Collections
import java.util.function.Function
import kotlin.math.roundToInt

class TextLayoutImpl(
    private val parent: LayoutGroupImpl,
    private val name: String,
    layer: Int,
    section: ConfigurationSection
): TextLayout, LayoutImpl(layer, section) {
    companion object {
        private val defaultWidth = WidthKey(Key.key("minecraft", "default"), 0)
        /** `translucent: true` 배경판 색. 셰이더(betterhealthbar_26_3/text.fsh isPlateColor)가 이 색을 반투명 회색으로 그린다. */
        private const val PLATE_KEY = (4 shl 16) or (5 shl 8) or 6
    }
    private val property = section.getConfigurationSection("properties")?.let {
        PlaceholderOption.of(it)
    } ?: PlaceholderOption.EMPTY
    private val text = section.getString("text").ifNull { "Unable to find 'text' configuration." }.run {
        TextManagerImpl.text(this).ifNull { "Unable to find this text: $this" }
    }
    private val height = (text.height().toDouble() * scale()).roundToInt().toHeight()
    private val textWidth = Collections.unmodifiableMap(HashMap<Int, Int>().apply {
        val div = height.toDouble() / text.height().toDouble()
        text.chatWidth().forEach {
            put(it.key, (it.value * div).roundToInt())
        }
    })
    private val align = section.getString("align").ifNull { "Unable to find 'align' command." }.run {
        TextAlign.valueOf(uppercase())
    }
    private val duration = section.getInt("duration", - 1)
    private val keys = ArrayList<WidthKey>()
    private val pattern = PlaceholderContainer.toString(
        property,
        section.getString("pattern").ifNull { "Unable to find 'pattern' command." }
    )
    private val background = section.getConfigurationSection("background")?.let {
        Background(it)
    }

    /**
     * A flat plate drawn behind the text that grows with it (centred on the text's x):
     * ```
     * background:
     *   color: "446c70"
     *   translucent: true  # optional: ignore color, draw a see-through grey plate (shader key colour)
     *   y: 62          # top edge, like an image's y
     *   height: 32
     *   padding: 8     # added on each side of the text
     *   layer: 1
     *   min-width:     # optional: also cover a row of `count` items, e.g. effect icons
     *     count: potion_effect_count
     *     step: 40
     *     width: 36
     *     text: "[entity_title]"  # optional: also cover this text, drawn by another entry in the same font
     * ```
     * The plate is built from solid tiles of power-of-two widths so any width is a few glyphs.
     */
    private inner class Background(section: ConfigurationSection) {
        private val color = (if (section.getBoolean("translucent")) PLATE_KEY else section.getString("color")?.toIntOrNull(16) ?: 0) or (0xFF shl 24)
        private val y = section.getInt("y")
        private val height = section.getInt("height").toHeight()
        val padding = section.getInt("padding")
        private val layer = section.getInt("layer", 1).coerceIn(1, 254)
        private val count = section.getString("min-width.count")?.let {
            PlaceholderContainer.parse(PlaceholderOption.EMPTY, it)
        }
        private val step = section.getInt("min-width.step")
        private val itemWidth = section.getInt("min-width.width")
        private val otherText = section.getString("min-width.text")?.let {
            PlaceholderContainer.toString(PlaceholderOption.EMPTY, it)
        }
        private val tiles = generateSequence(256) { if (it > 1) it / 2 else null }.toList()
        private lateinit var key: Key

        fun build(resource: PackResource) {
            val fontName = encodeKey(EncodeManager.EncodeNamespace.FONT, "${parent.name}/$name/background")
            key = createAdventureKey(fontName)
            val providers = tiles.mapIndexed { index, width ->
                val file = "${encodeKey(EncodeManager.EncodeNamespace.TEXTURES, "${parent.name}/text/$name/background_$width")}.png"
                resource.textures.add(file) {
                    BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).apply {
                        for (px in 0..<width) for (py in 0..<height) setRGB(px, py, color)
                    }.withOpacity(layer).toByteArray()
                }
                jsonObjectOf(
                    "type" to "bitmap",
                    "file" to "$NAMESPACE:$file",
                    "ascent" to y.toAscent(),
                    "height" to height,
                    "chars" to jsonArrayOf((ADVENTURE_START_INT + index).parseChar())
                )
            }
            resource.font.add("$fontName.json") {
                jsonObjectOf("providers" to jsonArrayOf(*providers.toTypedArray())).save()
            }
        }

        fun minWidth(event: HealthBarCreateEvent): Int {
            val n = (count?.value(event) as? Number)?.toInt() ?: 0
            return maxOf(
                if (n > 0) (n - 1) * step + itemWidth else 0,
                otherText?.let { length(it.apply(event)) } ?: 0
            )
        }

        fun component(width: Int): WidthComponent {
            var left = width
            var comp = EMPTY_WIDTH_COMPONENT
            tiles.forEachIndexed { index, tile ->
                while (left >= tile) {
                    comp += WidthComponent(tile, Component.text()
                        .font(key)
                        .content((ADVENTURE_START_INT + index).parseChar())
                        .append(NEGATIVE_ONE_SPACE_COMPONENT.component))
                    left -= tile
                }
            }
            return comp
        }
    }

    private fun length(component: Component): Int {
        return ((component as? TextComponent)?.let {
            val s = it.style()
            var i = 0
            if (s.hasDecoration(TextDecoration.BOLD)) i++
            if (s.hasDecoration(TextDecoration.ITALIC)) i++
            it.content().codePoints().map { c ->
                (if (c == ' '.code) 4 else (textWidth[c] ?: 0) + 1) + i
            }.sum()
        } ?: 0) + component.children().sumOf {
            length(it)
        }
    }

    override fun charWidth(): Map<Int, Int> = textWidth
    override fun align(): TextAlign = align
    override fun property(): PlaceholderOption.Property = property
    override fun pattern(): Function<HealthBarCreateEvent, Component> = pattern
    override fun height(): Int = height

    private class WidthKey(
        val key: Key,
        val x: Int,
    )

    fun build(resource: PackResource, count: Int) {
        background?.build(resource)
        val dataList = ArrayList<JsonData>()
        val fileParent = "${parent.name}/text/${layer()}"
        text.bitmap().forEachIndexed { index, textBitmap ->
            val fileName = "${encodeKey(EncodeManager.EncodeNamespace.TEXTURES, "$fileParent/${index + 1}")}.png"
            dataList.add(JsonData(
                "$NAMESPACE:$fileName",
                textBitmap.array
            ))
            resource.textures.add(fileName) {
                textBitmap.image.withOpacity(layer()).toByteArray()
            }
        }

        val map = HashMap<BitmapData, WidthKey>()
        for (i in 0..<count) {
            val y = y() + groupY() * i
            val keyName = encodeKey(EncodeManager.EncodeNamespace.FONT, "${parent.name}/$name/${i + 1}")
            keys.add(map.computeIfAbsent(BitmapData(keyName, y, height)) {
                resource.font.add("$keyName.json") {
                    val elements = arrayOf(jsonObjectOf(
                        "type" to "space",
                        "advances" to jsonObjectOf(" " to 4)
                    )) + dataList.map { data ->
                        jsonObjectOf(
                            "type" to "bitmap",
                            "file" to data.file,
                            "ascent" to y.toAscent(),
                            "height" to height,
                            "chars" to data.chars,
                        )
                    }
                    jsonObjectOf("providers" to jsonArrayOf(*elements)).save()
                }
                WidthKey(createAdventureKey(keyName), x() + groupX() * i)
            })
        }
    }

    override fun createRenderer(pair: HealthBarCreateEvent): TextRenderer {
        return Renderer(pair)
    }

    private inner class Renderer(
        private val pair: HealthBarCreateEvent
    ): TextRenderer {
        private var d = 0
        override fun hasNext(): Boolean {
            return duration < 0 || ++d <= duration
        }

        override fun canRender(): Boolean {
            return condition().apply(pair)
        }

        override fun layer(): Int = this@TextLayoutImpl.layer()

        override fun render(groupCount: Int): PixelComponent {
            val key = if (keys.isNotEmpty()) keys[groupCount.coerceAtMost(keys.lastIndex)] else defaultWidth
            val target = pattern.apply(pair)
            val component = WidthComponent(
                length(target),
                Component.text().append(target.font(key.key))
            )
            val textStart = key.x + when (align) {
                TextAlign.LEFT -> 0
                TextAlign.CENTER -> -component.width / 2
                TextAlign.RIGHT -> -component.width
            }
            val text = component.shadowColor(shadowColor())
            val bg = background ?: return text.toPixelComponent(textStart)
            val bgWidth = maxOf(component.width, bg.minWidth(pair)) + bg.padding * 2
            val bgStart = key.x - bgWidth / 2
            return (bg.component(bgWidth) + (textStart - bgStart - bgWidth).toSpaceComponent() + text)
                .toPixelComponent(bgStart)
        }

    }

    private class JsonData(
        val file: String,
        val chars: JsonArray
    )
}