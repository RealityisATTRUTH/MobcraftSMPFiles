package org.bench245.mobcraft.command

import org.bench245.mobcraft.Mobcraft
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

class SilverfishPearlCommand(private val plugin: Mobcraft) : CommandExecutor {
    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (sender !is Player) { sender.sendMessage("Only players can use this command."); return true }
        if (plugin.playerMobMap[sender.uniqueId]?.uppercase() != "SILVERFISH") {
            sender.sendMessage("§cOnly Silverfish can use this command.")
            return true
        }
        plugin.mobPowers.giveSilverfishPearl(sender, 1)
        sender.sendMessage("§5Your silverfish pearl has been summoned.")
        return true
    }
}
