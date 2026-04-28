package org.bench245.mobcraft.command

import org.bench245.mobcraft.Mobcraft
import org.bukkit.Material
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

class GiveItem(private val plugin: Mobcraft) : CommandExecutor {

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (sender !is Player) return true
        val player = sender

        val mobType = plugin.playerMobMap[player.uniqueId]?.uppercase() ?: run {
            player.sendMessage("§cYou don't have a mob assigned.")
            return true
        }
        if (args.isEmpty()) { player.sendMessage("§cUsage: /giveitem <mobitem> <amount>"); return true }

        val amount = if (args.size == 1) 1 else args[1].toIntOrNull() ?: 1

        when (mobType) {
            "GHAST" -> when (args[0].lowercase()) {
                "ghast_tear" -> giveItem(player, Material.GHAST_TEAR, amount)
                "gunpowder"  -> giveItem(player, Material.GUNPOWDER, amount)
                else -> player.sendMessage("§cInvalid type. Use 'ghast_tear' or 'gunpowder'.")
            }
            "BLAZE" -> when (args[0].lowercase()) {
                "blaze_rod" -> giveItem(player, Material.BLAZE_ROD, amount)
                else -> player.sendMessage("§cInvalid type. Use 'blaze_rod'.")
            }
            "ENDERMAN" -> when (args[0].lowercase()) {
                "ender_pearl" -> giveItem(player, Material.ENDER_PEARL, amount)
                else -> player.sendMessage("§cInvalid type. Use 'ender_pearl'.")
            }
            "TUFFGOLEM" -> when (args[0].lowercase()) {
                "tuff" -> giveItem(player, Material.TUFF, amount)
                else -> player.sendMessage("§cInvalid type. Use 'tuff'.")
            }
            "ENDER_DRAGON" -> when (args[0].lowercase()) {
                "dragon_egg"       -> giveItem(player, Material.DRAGON_EGG, amount)
                "dragon_breath"    -> giveItem(player, Material.DRAGON_BREATH, amount)
                "end_portal_frame" -> giveItem(player, Material.END_PORTAL_FRAME, amount)
                else -> player.sendMessage("§cInvalid type. Use 'dragon_egg', 'dragon_breath', or 'end_portal_frame'.")
            }
            "ELDER_GUARDIAN" -> when (args[0].lowercase()) {
                "sponge"     -> giveItem(player, Material.SPONGE, amount)
                "prismarine" -> giveItem(player, Material.PRISMARINE, amount)
                else -> player.sendMessage("§cInvalid type. Use 'sponge' or 'prismarine'.")
            }
            "SHULKER" -> when (args[0].lowercase()) {
                "shulker_shell" -> {
                    giveItem(player, Material.SHULKER_SHELL, amount)
                    // 1/1000 chance to also receive an elytra
                    if (java.util.Random().nextInt(100) == 0) {
                        giveItem(player, Material.ELYTRA, 1)
                        player.sendMessage("§5✦ The shells contained an Elytra!")
                    }
                }
                "shulker_box" -> giveItem(player, Material.SHULKER_BOX, amount)
                "end_rod"     -> giveItem(player, Material.END_ROD, amount)
                else -> player.sendMessage("§cInvalid type. Use 'shulker_shell', 'shulker_box', or 'end_rod'.")
            }
            "SILVERFISH" -> when (args[0].lowercase()) {
                "iron_nugget" -> giveItem(player, Material.IRON_NUGGET, amount)
                else -> player.sendMessage("§cInvalid type. Use 'iron_nugget'.")
            }
            "EVOKER" -> when (args[0].lowercase()) {
                "totem"   -> giveItem(player, Material.TOTEM_OF_UNDYING, amount)
                "emerald" -> giveItem(player, Material.EMERALD, amount)
                else -> player.sendMessage("§cInvalid type. Use 'totem' or 'emerald'.")
            }
            "DOLPHIN" -> when (args[0].lowercase()) {
                "cod"           -> giveItem(player, Material.COD, amount)
                "nautilus_shell"-> giveItem(player, Material.NAUTILUS_SHELL, amount)
                else -> player.sendMessage("§cInvalid type. Use 'cod' or 'nautilus_shell'.")
            }
            "KILLER_RABBIT" -> when (args[0].lowercase()) {
                "rabbit_foot" -> giveItem(player, Material.RABBIT_FOOT, amount)
                "rabbit"      -> giveItem(player, Material.RABBIT, amount)
                else -> player.sendMessage("§cInvalid type. Use 'rabbit_foot' or 'rabbit'.")
            }
        }
        return true
    }

    private fun giveItem(player: Player, material: Material, amount: Int) {
        player.inventory.addItem(ItemStack(material, amount))
    }
}
