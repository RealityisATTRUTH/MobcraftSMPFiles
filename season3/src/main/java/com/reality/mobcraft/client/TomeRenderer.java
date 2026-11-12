package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.serialization.MapCodec;
import com.reality.mobcraft.item.ModItems;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.book.BookModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.EnchantTableRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

/**
 * The Stronghold Tome (item/StrongholdTome), drawn with the enchanting table's own book model and
 * texture. Closed, it's a shut book. Hold right-click and the covers swing open, the book rises
 * and tips toward you, and the pages keep flipping, like the book over an enchanting table when
 * you walk up to it. Let go and it closes again, smoothly. How open it is is kept per holder,
 * so every player's book opens and shuts on its own, and others see yours open too.
 */
public final class TomeRenderer implements SpecialModelRenderer<TomeRenderer.Arg> {

    public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

    /** open 0 to 1, page flip in turns, time in ticks, and where it's drawn. */
    public record Arg(float open, float flip, float time, ItemDisplayContext context) {}

    public record Unbaked() implements SpecialModelRenderer.Unbaked<Arg> {
        @Override
        public SpecialModelRenderer<Arg> bake(SpecialModelRenderer.BakingContext context) {
            return new TomeRenderer(new BookModel(context.entityModelSet().bakeLayer(ModelLayers.BOOK)), context.sprites());
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }

    private final BookModel model;
    private final SpriteGetter sprites;

    private TomeRenderer(BookModel model, SpriteGetter sprites) {
        this.model = model;
        this.sprites = sprites;
    }

    /** Per holder: how open the book is, the page flip, and when it was last stepped (nanoseconds). */
    private static final Map<Object, float[]> OPEN = new WeakHashMap<>();
    private static final long START = System.nanoTime();

    @Override
    public Arg extractArgument(ItemStack stack) {
        ItemDisplayContext context = LensChain.updatingContext();
        ItemOwner owner = LensChain.updatingOwner();
        float time = (System.nanoTime() - START) / 5e7f;   // ticks
        if (owner == null || context == ItemDisplayContext.GUI) return new Arg(0f, 0f, time, context);
        LivingEntity living = owner.asLivingEntity();
        boolean reading = living != null && living.isUsingItem() && living.getUseItem().is(ModItems.STRONGHOLD_TOME);
        float[] s = OPEN.computeIfAbsent(living != null ? living : owner, k -> new float[]{0f, 0f, time});
        float dt = Mth.clamp(time - s[2], 0f, 5f);
        s[2] = time;
        // Opens over about a third of a second, shuts a bit faster.
        s[0] = Mth.clamp(s[0] + (reading ? dt / 7f : -dt / 5f), 0f, 1f);
        // Pages flip while it's open: one turn about every two seconds.
        if (s[0] > 0.5f) s[1] += dt / 40f;
        return new Arg(s[0], s[1], time, context);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> out) {
        out.accept(new Vector3f(0.1f, 0.1f, 0.1f));
        out.accept(new Vector3f(0.9f, 0.9f, 0.9f));
    }

    @Override
    public void submit(Arg arg, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean foil,
                       int outlineColor) {
        if (arg == null) return;
        float open = arg.open();
        float ease = open * open * (3 - 2 * open);
        poseStack.pushPose();
        poseStack.translate(0.5f, 0.5f, 0.5f);
        // Open, it lifts a little and bobs gently, like the book over an enchanting table.
        poseStack.translate(0f, ease * (0.12f + Mth.sin(arg.time() * 0.1f) * 0.02f), 0f);
        // The book model stands upright with its spine up the middle. Held, it faces you and opens
        // toward you; the item's display settings turn it the right way for each view.
        poseStack.rotateDegrees(Axis.YP, 90f);
        float flip = arg.flip();
        float flip1 = Mth.clamp(Mth.frac(flip + 0.25f) * 1.6f - 0.3f, 0f, 1f);
        float flip2 = Mth.clamp(Mth.frac(flip + 0.75f) * 1.6f - 0.3f, 0f, 1f);
        BookModel.State state = BookModel.State.forAnimation(arg.time(), flip1, flip2, ease);
        collector.submitModel(model, state, poseStack, light, OverlayTexture.NO_OVERLAY, -1,
                EnchantTableRenderer.BOOK_TEXTURE, sprites, outlineColor);
        poseStack.popPose();
    }
}
