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
        instance = this;
    }

    /** Per holder: how open the book is, the page flip, and when it was last stepped (nanoseconds). */
    private static final Map<Object, float[]> OPEN = new WeakHashMap<>();
    private static final long START = System.nanoTime();

    /** The renderer, once the game has built it, so the first-person hands can draw the book too. */
    private static TomeRenderer instance;

    public static float now() {
        return (System.nanoTime() - START) / 5e7f;   // ticks
    }

    public static boolean reading(LivingEntity living) {
        return living != null && living.isUsingItem() && living.getUseItem().is(ModItems.STRONGHOLD_TOME);
    }

    /**
     * Steps this holder's book: how open it is (0 to 1) and how far the pages have flipped. Opens over about a
     * third of a second and shuts a bit faster. Pages flip while it's open, one turn about every two seconds.
     * The arms (TomeArms) and the book share this, so they always move together.
     */
    public static float[] step(Object holder, boolean reading) {
        float time = now();
        float[] s = OPEN.computeIfAbsent(holder, k -> new float[]{0f, 0f, time});
        float dt = Mth.clamp(time - s[2], 0f, 5f);
        if (dt > 0f) {
            s[2] = time;
            s[0] = Mth.clamp(s[0] + (reading ? dt / 7f : -dt / 5f), 0f, 1f);
            if (s[0] > 0.5f) s[1] += dt / 40f;
        }
        return s;
    }

    /** How open a holder's book is right now, eased, for posing arms. */
    public static float openness(LivingEntity living) {
        float o = step(living, reading(living))[0];
        return o * o * (3 - 2 * o);
    }

    @Override
    public Arg extractArgument(ItemStack stack) {
        ItemDisplayContext context = LensChain.updatingContext();
        ItemOwner owner = LensChain.updatingOwner();
        float time = now();
        if (owner == null || context == ItemDisplayContext.GUI) return new Arg(0f, 0f, time, context);
        LivingEntity living = owner.asLivingEntity();
        float[] s = step(living != null ? living : owner, reading(living));
        return new Arg(s[0], s[1], time, context);
    }

    /** First person while reading: the book held open in both hands (TomeHandsMixin), facing the reader. */
    public static void submitHeld(LivingEntity reader, PoseStack poseStack, SubmitNodeCollector collector, int light) {
        if (instance == null) return;
        float[] s = step(reader, reading(reader));
        instance.draw(new Arg(s[0], s[1], now(), ItemDisplayContext.NONE), poseStack, collector, light, 0);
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
        ItemDisplayContext c = arg.context();
        boolean thirdPerson = c == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || c == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        boolean firstPerson = c == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || c == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        // In first person an open book is drawn between both hands instead (TomeHandsMixin).
        if (firstPerson && arg.open() > 0f) return;
        // Seen by others while it's open, it's held in both hands in front of the chest instead (submitInArms).
        if (thirdPerson && arg.open() > 0f) return;
        poseStack.pushPose();
        draw(arg, poseStack, collector, light, outlineColor);
        poseStack.popPose();
    }

    /**
     * Seen by others: the open book held out in both hands in front of the chest, the pages tipped up toward the
     * reader's face. Drawn from the player's own model space (MobLookLayer), where the arms (TomeArmsMixin) meet.
     */
    public static void submitInArms(float open, float flip, PoseStack poseStack, SubmitNodeCollector collector, int light) {
        if (instance == null || open <= 0f) return;
        poseStack.pushPose();
        // Model space: y runs down from the neck, the front is -z. Between the hands: 8.5 px down, 10.5 px out,
        // the pages tipped up toward the face and the covers toward anyone in front.
        poseStack.translate(0f, 8.5f / 16f, -10.5f / 16f);
        poseStack.rotateDegrees(Axis.ZP, 180f);
        poseStack.rotateDegrees(Axis.YP, 180f);
        poseStack.rotateDegrees(Axis.XP, 62f);
        poseStack.scale(0.75f, 0.75f, 0.75f);
        poseStack.translate(-0.5f, -0.5f, -0.5f);
        instance.draw(new Arg(open, flip, now(), ItemDisplayContext.NONE), poseStack, collector, light, 0);
        poseStack.popPose();
    }

    private void draw(Arg arg, PoseStack poseStack, SubmitNodeCollector collector, int light, int outlineColor) {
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
