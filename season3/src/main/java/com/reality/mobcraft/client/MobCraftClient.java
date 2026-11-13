package com.reality.mobcraft.client;

import com.reality.mobcraft.client.rts.RtsMarkers;
import com.reality.mobcraft.client.rts.TeamPings;
import com.reality.mobcraft.net.GhostSyncPayload;
import com.reality.mobcraft.net.GlowPayload;
import com.reality.mobcraft.net.ModListPayload;
import com.reality.mobcraft.net.OpenJeffMenuPayload;
import com.reality.mobcraft.net.OpenSettingsPayload;
import com.reality.mobcraft.net.TeamPingPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/** MobCraft Season 3, client entrypoint. */
public class MobCraftClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        SkybreakerClient.register();
        // Gloamite tools list their traits in the tooltip.
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            String kind = com.reality.mobcraft.item.GloamiteTraits.kind(stack);
            if (kind == null) return;
            int at = Math.min(1, lines.size());
            for (String t : com.reality.mobcraft.item.GloamiteTraits.TRAITS.get(kind)) {
                lines.add(at++, net.minecraft.network.chat.Component.literal(t).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE)
                        .append(net.minecraft.network.chat.Component.literal(" - " + com.reality.mobcraft.item.GloamiteTraits.WHAT.get(t))
                                .withStyle(net.minecraft.ChatFormatting.GRAY)));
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
        // The thrown Ghast Wisp: its 3D model spinning and tumbling through the air.
        // Creeper Essence: the charged item you threw, drawn full bright.
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.reality.mobcraft.item.CreeperEssence.ENTITY,
                context -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(context, 1.0f, true));
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(com.reality.mobcraft.item.GhastWisp.ENTITY,
                GhastWispRenderer::new);
        MobLookLayer.register();
        EvokerChainRenderer.register();
        TomeChainRenderer.register();
        TomeWordRenderer.register();
        // Binding Word: looking down and attacking while chained hits the chains, not the block.
        net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
            if (!level.isClientSide() || !com.reality.mobcraft.item.TomeBinding.isBound(player)
                    || player.getXRot() < com.reality.mobcraft.item.TomeBinding.LOOK_DOWN_ANGLE) return net.minecraft.world.InteractionResult.PASS;
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.reality.mobcraft.net.TomeChainHitPayload());
            return net.minecraft.world.InteractionResult.FAIL;
        });
        EssenceOrbs.register();
        ArmorIconOverlay.register();
        UpdateLogPanel.register();
        MobGuideScreen.register();


        ClientPlayNetworking.registerGlobalReceiver(TeamPingPayload.TYPE, (payload, context) ->
                TeamPings.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(GlowPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientGlow.apply(payload)));

        ClientPlayNetworking.registerGlobalReceiver(com.reality.mobcraft.net.EssenceOrbPayload.TYPE, (payload, context) ->
                context.client().execute(() -> EssenceOrbs.add(payload)));

        ClientPlayNetworking.registerGlobalReceiver(GhostSyncPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ClientGhosts.sync(context.client(), payload)));

        ClientPlayNetworking.registerGlobalReceiver(OpenSettingsPayload.TYPE, (payload, context) ->
                context.client().execute(() -> context.client().gui.setScreen(new MobCraftSettingsScreen())));

        ClientPlayNetworking.registerGlobalReceiver(OpenJeffMenuPayload.TYPE, (payload, context) ->
                context.client().execute(() -> context.client().gui.setScreen(new JeffMenuScreen(null))));

        InventoryMobButton.register();
        com.reality.mobcraft.client.rts.RtsView.register();
        KitClient.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientGlow.tick();
            // Charged items in flight glow orange.
            if (client.level != null) {
                for (net.minecraft.world.entity.Entity e : client.level.entitiesForRendering()) {
                    if (e instanceof com.reality.mobcraft.item.CreeperEssence.Thrown) {
                        ClientGlow.apply(new GlowPayload(e.getId(), 0xFF8A1E, 3));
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

        // Tell the server which mods we have, so it can turn away anti-blindness mods.
        // Sent from the tick, so it goes as soon as the server's channel is known.
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> modListSent = false);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientGlow.clear();
            ClientGhosts.reset();
        });
    }

    private static boolean modListSent = true;

    private static void sendModList(Minecraft client) {
        if (modListSent || client.player == null || !ClientPlayNetworking.canSend(ModListPayload.TYPE)) return;
        List<String> mods = new ArrayList<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) mods.add(mod.getMetadata().getId());
        ClientPlayNetworking.send(new ModListPayload(mods));
        modListSent = true;
    }
}
