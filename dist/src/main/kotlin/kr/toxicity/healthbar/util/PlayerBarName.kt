package kr.toxicity.healthbar.util

import kr.gomsv.kokonutCore.api.nickname.ColorNickLookup
import kr.gomsv.kokonutCore.api.title.TitleLookup
import kr.gomsv.kokonutCore.api.util.ServerNicknameUtil
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.Style
import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import java.util.concurrent.ConcurrentHashMap

/** 플레이어 체력바의 두 줄: 칭호와 장착한 색을 입힌 닉네임. 이름표(Kokonut_NameTag)와 같은 값을 MiniMessage로 돌려준다. */
object PlayerBarName {
    private val titles = ConcurrentHashMap<String, String>()

    fun nickname(player: Player): String {
        val id = player.uniqueId
        val name = ServerNicknameUtil.cachedNickname(id)
            ?.filter { it.isNotBlank() }?.orElse(player.name) ?: player.name
        return Bukkit.getServicesManager().load(ColorNickLookup::class.java)?.color(id)?.miniMessage(name)
            ?: MiniMessage.miniMessage().escapeTags(name)
    }

    /** 칭호가 없으면 빈 문자열. */
    fun title(player: Player): String {
        val title = Bukkit.getServicesManager().load(TitleLookup::class.java)
            ?.placeholder(player.uniqueId, "title").orEmpty()
        if (title.isBlank()) return ""
        if (titles.size > 512) titles.clear()
        return titles.computeIfAbsent(title) {
            MiniMessage.miniMessage().run { serialize(colorOnly(deserialize(it))) }
        }
    }

    /** 색만 남긴다. 굵게나 다른 폰트가 있으면 체력바 전용 폰트가 바뀌어 글자가 엉뚱한 곳에 그려진다. */
    private fun colorOnly(component: Component): Component = component
        .style(Style.style(component.color()))
        .children(component.children().map(::colorOnly))
}
