package org.bench245.mobcraft.command

import org.bench245.mobcraft.Mobcraft
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.entity.Player

class GiveItemCompleter(private val plugin: Mobcraft) : TabCompleter {
    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<out String>): List<String>? {
        if (sender !is Player) return emptyList()
        val mobType = plugin.playerMobMap[sender.uniqueId]?.uppercase() ?: return emptyList()
        return when (args.size) {
            1 -> when (mobType) {
                "GHAST"          -> listOf("ghast_tear", "gunpowder")
                "BLAZE"          -> listOf("blaze_rod")
                "ENDERMAN"       -> listOf("ender_pearl")
                "TUFFGOLEM"      -> listOf("tuff")
                "ENDER_DRAGON"   -> listOf("dragon_egg", "dragon_breath", "end_portal_frame")
                "ELDER_GUARDIAN" -> listOf("sponge", "prismarine")
                "SHULKER"        -> listOf("shulker_shell", "shulker_box", "end_rod")
                "SILVERFISH"     -> listOf("iron_nugget")
                "EVOKER"         -> listOf("totem", "emerald")
                "DOLPHIN"        -> listOf("cod", "nautilus_shell")
                "KILLER_RABBIT"  -> listOf("rabbit_foot", "rabbit")
                else -> emptyList()
            }
            else -> emptyList()
        }
    }
}
