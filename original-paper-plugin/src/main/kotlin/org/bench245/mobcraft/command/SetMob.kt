package org.bench245.mobcraft.command

import org.bench245.mobcraft.Mobcraft
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender

class SetMob(private val plugin: Mobcraft) : CommandExecutor {
    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (!sender.isOp) { sender.sendMessage("§cYou don't have permission to use this command."); return true }
        if (args.size < 2) { sender.sendMessage("§cUsage: /setmob <player> <mob>"); return true }
        val player = Bukkit.getPlayer(args[0]) ?: run { sender.sendMessage("§cPlayer '${args[0]}' not found or is not online."); return true }
        val mob = args[1].uppercase()
        plugin.initializeMob(player, mob)
        plugin.setPlayerMob(player, mob)
        plugin.takenMobs.add(args[1])
        sender.sendMessage("§aSet ${player.name}'s mob to $mob.")
        player.sendMessage("§aYou have been set as a §e$mob§a.")
        return true
    }
}
