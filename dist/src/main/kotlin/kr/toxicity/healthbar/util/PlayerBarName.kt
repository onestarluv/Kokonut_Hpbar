package kr.toxicity.healthbar.util

import kr.gomsv.kokonutCore.api.title.TitleLookup
import kr.gomsv.kokonutCore.api.util.ServerNicknameUtil
import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.Bukkit
import org.bukkit.entity.Player

object PlayerBarName {
    fun resolve(player: Player): String {
        val id = player.uniqueId
        val nickname = ServerNicknameUtil.cachedNickname(id)
            ?.filter { it.isNotBlank() }?.orElse(player.name) ?: player.name
        val title = Bukkit.getServicesManager().load(TitleLookup::class.java)
            ?.placeholder(id, "title_plain").orEmpty()
        val label = if (title.isBlank()) nickname else "$title $nickname"
        return MiniMessage.miniMessage().escapeTags(label)
    }
}
