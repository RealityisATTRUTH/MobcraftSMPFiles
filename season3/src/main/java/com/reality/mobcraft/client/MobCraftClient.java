package com.reality.mobcraft.client;

import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.client.rts.RtsMarkers;
import com.reality.mobcraft.client.rts.RtsView;
import com.reality.mobcraft.client.rts.TeamPings;
import com.reality.mobcraft.compat.RenderLayers;
import com.reality.mobcraft.item.CreeperEssence;
import com.reality.mobcraft.item.EnchantCap;
import com.reality.mobcraft.item.GhastWisp;
import com.reality.mobcraft.item.MobThrowables;
import com.reality.mobcraft.item.GloamiteTraits;
import com.reality.mobcraft.item.Hush;
import com.reality.mobcraft.item.Tiers;
import com.reality.mobcraft.item.TomeBinding;
import com.reality.mobcraft.mixin.client.MultiPlayerGameModeAccessor;
import com.reality.mobcraft.mob.kit.WebNet;
import com.reality.mobcraft.net.EssenceOrbPayload;
import com.reality.mobcraft.net.GhostSyncPayload;
import com.reality.mobcraft.net.GlowPayload;
import com.reality.mobcraft.net.HushResetPayload;
import com.reality.mobcraft.net.ModListPayload;
import com.reality.mobcraft.net.OpenJeffMenuPayload;
import com.reality.mobcraft.net.OpenSettingsPayload;
import com.reality.mobcraft.net.TeamPingPayload;
import com.reality.mobcraft.net.TomeChainHitPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.component.SwingAnimation;

public class MobCraftClient implements ClientModInitializer {
    private static boolean hushedLastTick;
    private static boolean modListSent = true;

    @Override
    public void onInitializeClient() {
        SkybreakerClient.register();
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            Tiers.Tier tier = Tiers.tier(stack);
            if (tier != null && tier.desc() != null && !lines.isEmpty()) {
                lines.add(1, Component.literal(tier.desc()).withStyle(tier.color()));
            }
        });
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            int n = EnchantCap.count(stack);
            int cap = EnchantCap.cap(stack);
            if (n != 0 && cap != Integer.MAX_VALUE) {
                lines.add(Component.literal("MobCraft enchants: " + n + "/" + cap).withStyle(n >= cap ? ChatFormatting.GOLD : ChatFormatting.GRAY));
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            LocalPlayer p = client.player;
            if (p != null && !client.isPaused() && Tiers.wearing(p, "itchy")) {
                if (p.getRandom().nextInt(1200) == 0) {
                    p.swing(InteractionHand.OFF_HAND, SwingAnimation.DEFAULT, true);
                    SkybreakerClient.shake = Math.max(SkybreakerClient.shake, 8);
                    p.level().playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8F, 1.6F, false);
                }
            }
        });
        ItemTooltipCallback.EVENT
            .register(
                (stack, context, flag, lines) -> {
                    String kind = GloamiteTraits.kind(stack);
                    if (kind != null) {
                        int at = Math.min(1, lines.size());

                        for (String t : GloamiteTraits.rolled(stack)) {
                            lines.add(
                                at++,
                                Component.literal(t)
                                    .withStyle(ChatFormatting.LIGHT_PURPLE)
                                    .append(Component.literal(" - " + GloamiteTraits.WHAT.get(t)).withStyle(ChatFormatting.GRAY))
                            );
                        }
                    }
                }
            );
        ClientPlayNetworking.registerGlobalReceiver(HushResetPayload.TYPE, (payload, context) -> {
            MultiPlayerGameModeAccessor gm = (MultiPlayerGameModeAccessor)context.client().gameMode;
            if (gm != null && payload.pos().equals(gm.mobcraft$destroyBlockPos())) {
                gm.mobcraft$setDestroyProgress(0.0F);
                gm.mobcraft$setDestroyTicks(0.0F);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean now = client.player != null && Hush.hushed(client.player);
            if (now && !hushedLastTick) {
                client.getSoundManager().stop();
            }

            hushedLastTick = now;
        });
        HudElementRegistry.addLast(MobCraft.id("hushed"), (graphics, tick) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                Long until = (Long)mc.player.getAttached(Hush.HUSHED);
                if (until != null) {
                    long left = until - mc.player.level().getGameTime();
                    if (left > 0L) {
                        graphics.centeredText(mc.font, "The world is silent  " + (left / 20L + 1L) + "s", graphics.guiWidth() / 2, 12, -6560357);
                    }
                }
            }
        });
        HudConfig.load();
        AbilityKeys.register();
        EnergyHud.register();
        SenseMarkers.register();
        BlindOverlay.register();
        HelmetUpgradeLayer.register();
        SkullVisorLayer.register();
        RabbitDisguise.register();
        EntityRendererRegistry.register(CreeperEssence.ENTITY, context -> new ThrownItemRenderer<>(context, 1.0F, true));
        EntityRendererRegistry.register(GhastWisp.ENTITY, context -> new FlyingItemRenderer<>(context, 1, 24, 9, true));
        EntityRendererRegistry.register(MobThrowables.ENTITY, context -> new FlyingItemRenderer<>(context, 1.7f, 7, 16, false));
        EntityRendererRegistry.register(WebNet.ENTITY, WebNetRenderer::new);
        MobLookLayer.register();
        ColossusRenderer.register();
        ThornCrownLayer.register();
        SaddleLayer.register();
        CarriedLayer.register();
        MobArmorLayer.register();
        AllayFlight.register();
        GloamwalkerRenderer.register();
        RenderLayers.register();
        ClientTickEvents.END_CLIENT_TICK.register(GloamwingsClient::tick);
        EvokerChainRenderer.register();
        SpiderLegs.register();
        WebbedRenderer.register();
        SlimeShape.register();
        MagmaShape.register();
        MeteorClient.register();
        TomeChainRenderer.register();
        TomeWordRenderer.register();
        ShadowHandRenderer.register();
        GearEnchantsClient.register();
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
            if (level.isClientSide() && TomeBinding.isBound(player) && !(player.getXRot() < 40.0F)) {
                ClientPlayNetworking.send(new TomeChainHitPayload());
                return InteractionResult.FAIL;
            } else {
                return InteractionResult.PASS;
            }
        });
        EssenceOrbs.register();
        ArmorIconOverlay.register();
        UpdateLogPanel.register();
        MobGuideScreen.register();
        ClientPlayNetworking.registerGlobalReceiver(TeamPingPayload.TYPE, (payload, context) -> TeamPings.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(GlowPayload.TYPE, (payload, context) -> context.client().execute(() -> ClientGlow.apply(payload)));
        ClientPlayNetworking.registerGlobalReceiver(EssenceOrbPayload.TYPE, (payload, context) -> context.client().execute(() -> EssenceOrbs.add(payload)));
        ClientPlayNetworking.registerGlobalReceiver(
            GhostSyncPayload.TYPE, (payload, context) -> context.client().execute(() -> ClientGhosts.sync(context.client(), payload))
        );
        ClientPlayNetworking.registerGlobalReceiver(
            OpenSettingsPayload.TYPE, (payload, context) -> context.client().execute(() -> context.client().gui.setScreen(new MobCraftSettingsScreen()))
        );
        ClientPlayNetworking.registerGlobalReceiver(
            OpenJeffMenuPayload.TYPE, (payload, context) -> context.client().execute(() -> context.client().gui.setScreen(new JeffMenuScreen(null)))
        );
        InventoryMobButton.register();
        RtsView.register();
        KitClient.register();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientGlow.tick();
            if (client.level != null) {
                for (Entity e : client.level.entitiesForRendering()) {
                    if (e instanceof CreeperEssence.Thrown) {
                        ClientGlow.apply(new GlowPayload(e.getId(), 16747038, 3));
                    }
                }
            }

            AbilityKeys.tick(client);
            RtsMarkers.tick(client);
            TeamPings.tick(client);
            BlindOverlay.tick(client);
            ClientGhosts.tick(client);
            sendModList(client);
            KitClient.tick(client);
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> modListSent = false);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientGlow.clear();
            ClientGhosts.reset();
        });
    }

    private static void sendModList(Minecraft client) {
        if (!modListSent && client.player != null && ClientPlayNetworking.canSend(ModListPayload.TYPE)) {
            List<String> mods = new ArrayList<>();

            for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
                mods.add(mod.getMetadata().getId());
            }

            ClientPlayNetworking.send(new ModListPayload(mods));
            modListSent = true;
        }
    }
}
