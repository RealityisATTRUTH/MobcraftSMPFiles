package com.reality.mobcraft.client;

import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.outer.Gloamwalker;
import java.util.Objects;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

public class GloamwalkerRenderer extends MobRenderer<Gloamwalker, GloamwalkerRenderState, GloamwalkerModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(MobCraft.id("gloamwalker"), "main");
    private static final Identifier TEXTURE = MobCraft.id("textures/entity/gloamwalker.png");
    private static final RenderType GLOW = RenderTypes.eyes(MobCraft.id("textures/entity/gloamwalker_glow.png"));

    public GloamwalkerRenderer(Context context) {
        super(context, new GloamwalkerModel(context.bakeLayer(LAYER)), 0.5F);
        this.addLayer(new EyesLayer<GloamwalkerRenderState, GloamwalkerModel>(this) {
            {
                Objects.requireNonNull(GloamwalkerRenderer.this);
            }

            @Override
            public RenderType renderType() {
                return GloamwalkerRenderer.GLOW;
            }
        });
    }

    public static void register() {
        ModelLayerRegistry.registerModelLayer(LAYER, () -> ColossusModelParts.create("gloamwalker"));
        EntityRendererRegistry.register(Gloamwalker.TYPE, GloamwalkerRenderer::new);
    }

    public Identifier getTextureLocation(GloamwalkerRenderState state) {
        return TEXTURE;
    }

    public GloamwalkerRenderState createRenderState() {
        return new GloamwalkerRenderState();
    }

    public void extractRenderState(Gloamwalker entity, GloamwalkerRenderState state, float partial) {
        super.extractRenderState(entity, state, partial);
        state.creepy = entity.isCreepy();
    }
}
