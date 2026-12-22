package com.reality.mobcraft;

import com.reality.mobcraft.boss.Colossus;
import com.reality.mobcraft.boss.Court;
import com.reality.mobcraft.boss.CourtPortal;
import com.reality.mobcraft.boss.ThornCrown;
import com.reality.mobcraft.effect.ModEffects;
import com.reality.mobcraft.item.ArmorUpgradeRecipe;
import com.reality.mobcraft.item.ArmorUpgrades;
import com.reality.mobcraft.item.CreeperEssence;
import com.reality.mobcraft.item.Duskvein;
import com.reality.mobcraft.item.DuskveinAnvil;
import com.reality.mobcraft.item.EvokerEssence;
import com.reality.mobcraft.item.GearEnchants;
import com.reality.mobcraft.item.GhastWisp;
import com.reality.mobcraft.item.Gloamite;
import com.reality.mobcraft.item.GloamiteTraits;
import com.reality.mobcraft.item.Hush;
import com.reality.mobcraft.item.MaceEnchants;
import com.reality.mobcraft.item.MobRelics;
import com.reality.mobcraft.item.ModItems;
import com.reality.mobcraft.item.RabbitEars;
import com.reality.mobcraft.item.Shadow;
import com.reality.mobcraft.item.ShulkerEssence;
import com.reality.mobcraft.item.Skybreaker;
import com.reality.mobcraft.item.StrongholdTome;
import com.reality.mobcraft.item.Tiers;
import com.reality.mobcraft.item.TomeBinding;
import com.reality.mobcraft.item.TomePowers;
import com.reality.mobcraft.item.UnseenHand;
import com.reality.mobcraft.mob.Jeff;
import com.reality.mobcraft.mob.MobAbilities;
import com.reality.mobcraft.mob.MobAttachments;
import com.reality.mobcraft.mob.MobCommands;
import com.reality.mobcraft.mob.MobDrops;
import com.reality.mobcraft.mob.MobItems;
import com.reality.mobcraft.mob.MobKits;
import com.reality.mobcraft.mob.MobRoster;
import com.reality.mobcraft.mob.MobTicker;
import com.reality.mobcraft.mob.MobType;
import com.reality.mobcraft.mob.PlayerMob;
import com.reality.mobcraft.mob.Ultimate;
import com.reality.mobcraft.mob.kit.BlazeKit;
import com.reality.mobcraft.mob.kit.DeathOnce;
import com.reality.mobcraft.mob.kit.KitEvents;
import com.reality.mobcraft.mob.kit.LlamaPack;
import com.reality.mobcraft.mob.kit.Patina;
import com.reality.mobcraft.mob.kit.RabbitKit;
import com.reality.mobcraft.mob.kit.SculkEruption;
import com.reality.mobcraft.mob.kit.ShulkerKit;
import com.reality.mobcraft.mob.kit.SkeletonKit;
import com.reality.mobcraft.mob.kit.SpellFx;
import com.reality.mobcraft.mob.kit.SpiderClimb;
import com.reality.mobcraft.mob.kit.StarDeath;
import com.reality.mobcraft.mob.kit.UltimateFx;
import com.reality.mobcraft.mob.kit.VillagerKit;
import com.reality.mobcraft.mob.kit.WebNet;
import com.reality.mobcraft.mob.kit.Webbed;
import com.reality.mobcraft.mob.kit.CreakingHeart;
import com.reality.mobcraft.mob.kit.Engulf;
import com.reality.mobcraft.mob.kit.Insomnia;
import com.reality.mobcraft.net.AbilityPayload;
import com.reality.mobcraft.net.ArmorPowerPayload;
import com.reality.mobcraft.net.AttackOrderPayload;
import com.reality.mobcraft.net.CityTeleportPayload;
import com.reality.mobcraft.net.DoubleJumpPayload;
import com.reality.mobcraft.net.EssenceOrbPayload;
import com.reality.mobcraft.net.EssencePayload;
import com.reality.mobcraft.net.GhostSyncPayload;
import com.reality.mobcraft.net.GiveItemPayload;
import com.reality.mobcraft.net.GlowPayload;
import com.reality.mobcraft.net.JeffGivePayload;
import com.reality.mobcraft.net.MoveOrderPayload;
import com.reality.mobcraft.net.OpenJeffMenuPayload;
import com.reality.mobcraft.net.OpenSettingsPayload;
import com.reality.mobcraft.net.PingPayload;
import com.reality.mobcraft.net.RtsCommandPayload;
import com.reality.mobcraft.net.RtsSelectionPayload;
import com.reality.mobcraft.net.RtsStatePayload;
import com.reality.mobcraft.net.SetGroupsPayload;
import com.reality.mobcraft.net.SpiderHoldPayload;
import com.reality.mobcraft.net.TeamPingPayload;
import com.reality.mobcraft.net.ToggleAbilityPayload;
import com.reality.mobcraft.net.ToggleBehaviorPayload;
import com.reality.mobcraft.outer.GaolLocate;
import com.reality.mobcraft.outer.Outer;
import com.reality.mobcraft.rts.MobBehavior;
import com.reality.mobcraft.rts.PetSystem;
import com.reality.mobcraft.rts.RtsControl;
import com.reality.mobcraft.rts.RtsGroups;
import com.reality.mobcraft.rts.RtsHeld;
import com.reality.mobcraft.rts.RtsMobOrders;
import com.reality.mobcraft.rts.RtsNoInfest;
import com.reality.mobcraft.rts.RtsOrders;
import com.reality.mobcraft.rts.RtsPings;
import com.reality.mobcraft.rts.RtsStances;
import com.reality.mobcraft.rts.RtsState;
import com.reality.mobcraft.rts.TeamList;
import com.reality.mobcraft.shop.PiglinShop;
import com.reality.mobcraft.warden.Senses;
import com.reality.mobcraft.warden.WardenEcholocation;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Mob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MobCraft implements ModInitializer {
    public static final String MOD_ID = "mobcraft";
    public static final Logger LOGGER = LoggerFactory.getLogger("mobcraft");

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("mobcraft", path);
    }

    @Override
    public void onInitialize() {
        MobAttachments.init();
        ModItems.init();
        GhastWisp.register();
        WebNet.register();
        Webbed.register();
        Engulf.register();
        Insomnia.register();
        CreakingHeart.register();
        LlamaPack.register();
        Patina.register();
        RabbitEars.register();
        ModEffects.init();
        ArmorUpgrades.register();
        MobRelics.register();
        ShulkerEssence.register();
        CreeperEssence.register();
        StrongholdTome.register();
        TomeBinding.register();
        Duskvein.register();
        Gloamite.register();
        MaceEnchants.register();
        GloamiteTraits.register();
        Tiers.register();
        Shadow.register();
        UnseenHand.register();
        Hush.register();
        GearEnchants.register();
        Skybreaker.register();
        TomePowers.register();
        DuskveinAnvil.register();
        EvokerEssence.register();
        ArmorUpgradeRecipe.register();
        MobKits.init();
        KitEvents.register();
        ClientCheck.register();
        AntiCheat.register();
        Ultimate.register();
        SculkEruption.register();
        UltimateFx.register();
        com.reality.mobcraft.mob.kit.moves.ProjectileHits.register();
        com.reality.mobcraft.mob.kit.moves.TempBlocks.register();
        com.reality.mobcraft.mob.kit.moves.Scenery.register();
        com.reality.mobcraft.mob.kit.Theft.register();
        com.reality.mobcraft.ride.Saddles.register();
        com.reality.mobcraft.mob.kit.SpiderHarness.register();
        com.reality.mobcraft.mob.kit.Outbreak.register();
        SpellFx.register();
        StarDeath.register();
        MobAdvancements.register();
        PetSystem.register();
        MobRoster.register();
        PiglinShop.register();
        Colossus.register();
        ThornCrown.register();
        CourtPortal.register();
        Court.register();
        Outer.register();
        PayloadTypeRegistry.clientboundPlay().register(GlowPayload.TYPE, GlowPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GhostSyncPayload.TYPE, GhostSyncPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(EssenceOrbPayload.TYPE, EssenceOrbPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(OpenSettingsPayload.TYPE, OpenSettingsPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(OpenJeffMenuPayload.TYPE, OpenJeffMenuPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(JeffGivePayload.TYPE, JeffGivePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AbilityPayload.TYPE, AbilityPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ToggleAbilityPayload.TYPE, ToggleAbilityPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(MoveOrderPayload.TYPE, MoveOrderPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AttackOrderPayload.TYPE, AttackOrderPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(RtsCommandPayload.TYPE, RtsCommandPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PingPayload.TYPE, PingPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SpiderHoldPayload.TYPE, SpiderHoldPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(TeamPingPayload.TYPE, TeamPingPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SetGroupsPayload.TYPE, SetGroupsPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(RtsStatePayload.TYPE, RtsStatePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(RtsSelectionPayload.TYPE, RtsSelectionPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ToggleBehaviorPayload.TYPE, ToggleBehaviorPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(CityTeleportPayload.TYPE, CityTeleportPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(DoubleJumpPayload.TYPE, DoubleJumpPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ArmorPowerPayload.TYPE, ArmorPowerPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(EssencePayload.TYPE, EssencePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(EssencePayload.TYPE, (payload, context) -> ShulkerEssence.usePower(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(ArmorPowerPayload.TYPE, (payload, context) -> ArmorUpgrades.usePower(context.player(), payload.sneaking()));
        ServerPlayNetworking.registerGlobalReceiver(DoubleJumpPayload.TYPE, (payload, context) -> RabbitKit.doubleJump(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(
            CityTeleportPayload.TYPE, (payload, context) -> ShulkerKit.rtsTeleport(context.player(), payload.x(), payload.z(), payload.shulkerId())
        );
        ServerPlayNetworking.registerGlobalReceiver(ToggleBehaviorPayload.TYPE, (payload, context) -> {
            if ("senses".equals(payload.behavior())) {
                Senses.set(context.player(), payload.enabled());
            } else if ("skeleton_horsemen".equals(payload.behavior())) {
                SkeletonKit.setHorsemen(context.player(), payload.enabled());
            } else if ("blaze_rod".equals(payload.behavior())) {
                BlazeKit.setRodFiring(context.player(), payload.enabled());
            } else {
                MobBehavior.set(context.player(), payload.behavior(), payload.enabled());
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(RtsStatePayload.TYPE, (payload, context) -> {
            RtsState.set(context.player(), payload.active());
            if (!payload.active()) {
                RtsHeld.clear(context.player());
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(RtsSelectionPayload.TYPE, (payload, context) -> RtsHeld.setSelection(context.player(), payload.entityIds()));
        ServerLivingEntityEvents.ALLOW_DAMAGE
            .register((entity, source, amount) -> !(source.is(DamageTypes.CRAMMING) && entity instanceof Mob mob) || !RtsMobOrders.isBusy(mob));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            RtsState.set(handler.player, false);
            RtsHeld.clear(handler.player);
        });
        ServerPlayNetworking.registerGlobalReceiver(SetGroupsPayload.TYPE, (payload, context) -> {
            if (RtsGroups.isReasonable(payload.lines())) {
                if (payload.lines().isEmpty()) {
                    context.player().removeAttached(MobAttachments.RTS_GROUPS);
                } else {
                    context.player().setAttached(MobAttachments.RTS_GROUPS, List.copyOf(payload.lines()));
                    MobAdvancements.award(context.player(), "first_army");
                    if (payload.lines().stream().anyMatch(line -> line.endsWith("|aggressive"))) {
                        MobAdvancements.award(context.player(), "aggressive");
                    }
                }
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(MoveOrderPayload.TYPE, (payload, context) -> RtsOrders.move(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(AttackOrderPayload.TYPE, (payload, context) -> RtsOrders.attack(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(RtsCommandPayload.TYPE, (payload, context) -> RtsOrders.command(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(SpiderHoldPayload.TYPE, (payload, context) -> SpiderClimb.claim(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(PingPayload.TYPE, (payload, context) -> RtsPings.ping(context.player(), payload));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> RtsPings.forget(handler.player));
        ServerTickEvents.END_SERVER_TICK.register(RtsControl::tick);
        ServerTickEvents.END_SERVER_TICK.register(RtsMobOrders::tick);
        ServerTickEvents.END_SERVER_TICK.register(RtsStances::tick);
        ServerTickEvents.END_SERVER_TICK.register(RtsNoInfest::tick);
        ServerTickEvents.END_SERVER_TICK.register(RtsHeld::tick);
        PayloadTypeRegistry.serverboundPlay().register(GiveItemPayload.TYPE, GiveItemPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(AbilityPayload.TYPE, (payload, context) -> {
            int slot = payload.slot();
            if (slot == 3) {
                Ultimate.use(context.player());
            } else if (slot >= 0 && slot <= 2) {
                MobType type = PlayerMob.get(context.player());
                if (type != null) {
                    MobKits.get(type).onAbility(context.player(), slot, payload.sneaking());
                }
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(ToggleAbilityPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            MobType type = PlayerMob.get(player);
            if (MobAbilities.belongsTo(type, payload.abilityId())) {
                MobAbilities.setEnabled(player, payload.abilityId(), payload.enabled());
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(GiveItemPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            String message = MobItems.give(player, payload.itemId(), payload.count(), payload.drop());
            player.sendSystemMessage(Component.literal(message));
        });
        ServerPlayNetworking.registerGlobalReceiver(
            JeffGivePayload.TYPE, (payload, context) -> VillagerKit.giveFromMenu(context.player(), payload.itemId(), payload.count())
        );
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayer player) {
                MobType type = PlayerMob.get(player);
                if (type != null && DeathOnce.first(player, "drops")) {
                    MobDrops.dropAt(player, type);
                }
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            MobTicker.tick(server);
            ArmorUpgrades.tick(server);
            WardenEcholocation.tick(server);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            MobCommands.register(dispatcher);
            TestCommands.register(dispatcher);
            RtsControl.registerCommands(dispatcher);
            Jeff.registerCommand(dispatcher);
            AntiCheat.registerCommand(dispatcher);
            TeamList.register(dispatcher);
            PetSystem.registerCommands(dispatcher);
            GaolLocate.register(dispatcher);
        });
        LOGGER.info("MobCraft Season 3 beta loaded.");
    }
}
