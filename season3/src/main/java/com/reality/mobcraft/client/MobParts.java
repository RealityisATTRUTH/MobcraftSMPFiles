package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiFunction;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * The ears, horns, tails and wings a mob player wears, for the mobs in MobPartShapes. This class builds and
 * moves them. MobPartShapes says what each mob has.
 *
 * A Look is one mob's parts. Each part is a Joint: some boxes cut from the mob's own vanilla texture, turning
 * about one point on the player's head or body. Joints can hang off other joints, for tails that bend. Every
 * joint has a Motion, so nothing sits still. Distances are in model pixels, 16 to a block: +y is down, +z is
 * out of the back, and +x is the player's left.
 *
 * Models are shared by every player with that mob, so a Motion may only use the render state it's given.
 */
public final class MobParts {

    /** Whether the player wears something on the chest, which pushes parts on the back outward. */
    static final RenderStateDataKey<Boolean> CHESTPLATE = RenderStateDataKey.create(() -> "mobcraft wears chestplate");

    /** Worn armor stands 1 pixel off the body. Parts move out with it. */
    private static final float HELMET_SIZE = 1.2f;
    private static final float HEAD_MIDDLE = -4;
    private static final float CHESTPLATE_DEPTH = 1;
    private static final int FULL_LIGHT = 15728880;

    private MobParts() {}

    /** Turns a joint for this frame, starting from where it rests. t is the player's age in ticks. */
    interface Motion {
        void move(Joint joint, AvatarRenderState state, float t);
    }

    // --- Building ----------------------------------------------------------------------------

    static final class Joint {
        final List<Joint> children = new ArrayList<>();
        private final CubeListBuilder cubes = CubeListBuilder.create();
        private final float restX, restY, restZ;
        private float restXRot, restYRot, restZRot;
        private float xSize = 1, ySize = 1, zSize = 1;
        private boolean underArmor;
        private Motion motion = (joint, state, t) -> {};
        /** 1 for the player's left, -1 for the right, 0 in the middle. Motions use it to mirror. */
        int side;
        ModelPart part;

        private Joint(float x, float y, float z) {
            restX = x;
            restY = y;
            restZ = z;
            side = x > 0 ? 1 : x < 0 ? -1 : 0;
        }

        Joint rot(double x, double y, double z) {
            restXRot = (float) x;
            restYRot = (float) y;
            restZRot = (float) z;
            return this;
        }

        Joint size(double size) {
            return stretch(size, size, size);
        }

        Joint stretch(double x, double y, double z) {
            xSize = (float) x;
            ySize = (float) y;
            zSize = (float) z;
            return this;
        }

        /** Wraps round the chest, so a chestplate covers it. */
        Joint underArmor() {
            underArmor = true;
            return this;
        }

        Joint side(int side) {
            this.side = side;
            return this;
        }

        Joint moves(Motion motion) {
            this.motion = motion;
            return this;
        }

        /** A box with its texture at (u, v), laid out like any vanilla model box. */
        Joint box(int u, int v, double x, double y, double z, double w, double h, double d) {
            return box(u, v, x, y, z, w, h, d, 0, false);
        }

        Joint box(int u, int v, double x, double y, double z, double w, double h, double d, double grow, boolean mirror) {
            cubes.mirror(mirror).texOffs(u, v).addBox((float) x, (float) y, (float) z, (float) w, (float) h, (float) d,
                    new CubeDeformation((float) grow));
            return this;
        }

        /** Adds a joint that hangs off this one, and returns the new one. */
        Joint child(double x, double y, double z) {
            Joint child = new Joint((float) x, (float) y, (float) z);
            child.side = side;
            children.add(child);
            return child;
        }

        private void build(PartDefinition parent, int index) {
            PartDefinition mine = parent.addOrReplaceChild("joint" + index, cubes, PartPose.ZERO);
            for (int i = 0; i < children.size(); i++) children.get(i).build(mine, i);
        }

        private void link(ModelPart parent, int index) {
            part = parent.getChild("joint" + index);
            for (int i = 0; i < children.size(); i++) children.get(i).link(part, i);
        }

        private void pose(AvatarRenderState state) {
            part.visible = !(underArmor && Boolean.TRUE.equals(state.getData(CHESTPLATE)));
            part.x = restX;
            part.y = restY;
            part.z = restZ;
            part.xRot = restXRot;
            part.yRot = restYRot;
            part.zRot = restZRot;
            part.xScale = xSize;
            part.yScale = ySize;
            part.zScale = zSize;
            motion.move(this, state, state.ageInTicks);
            for (Joint child : children) child.pose(state);
        }
    }

    static final class Look {
        private final int width, height;
        private final Identifier texture;
        private Identifier cursed;
        private boolean glowing, clear, wings, isHead;
        private final List<Joint> head = new ArrayList<>();
        private final List<Joint> body = new ArrayList<>();
        private EntityModel<AvatarRenderState> model;

        /** texture is under textures/entity, width and height are its size in the vanilla model. */
        Look(String texture, int width, int height) {
            this.texture = vanilla(texture);
            this.width = width;
            this.height = height;
        }

        private static Identifier vanilla(String texture) {
            return Identifier.withDefaultNamespace("textures/entity/" + texture + ".png");
        }

        /** Uses another texture while cursed. */
        Look whileCursed(String texture) {
            cursed = vanilla(texture);
            return this;
        }

        Look glowing() {
            glowing = true;
            return this;
        }

        /** See-through, like a slime. */
        Look clear() {
            clear = true;
            return this;
        }

        /** Takes the place of the player's own head, which isn't drawn. A helmet goes on over it. */
        Look asHead() {
            isHead = true;
            return this;
        }

        /** Has wings that open in flight, and hides them under an elytra. */
        Look winged() {
            wings = true;
            return this;
        }

        boolean hasWings() {
            return wings;
        }

        Joint head(double x, double y, double z) {
            return add(head, x, y, z);
        }

        Joint body(double x, double y, double z) {
            return add(body, x, y, z);
        }

        private static Joint add(List<Joint> to, double x, double y, double z) {
            Joint joint = new Joint((float) x, (float) y, (float) z);
            to.add(joint);
            return joint;
        }

        /** Adds a left one, then its mirror image on the right. */
        Look pair(BiFunction<Look, Integer, Joint> part) {
            part.apply(this, 1).side(1);
            part.apply(this, -1).side(-1);
            return this;
        }

        private EntityModel<AvatarRenderState> model() {
            if (model == null) model = bake();
            return model;
        }

        private EntityModel<AvatarRenderState> bake() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition headRig = rig(mesh, "head");
            PartDefinition bodyRig = rig(mesh, "body");
            for (int i = 0; i < head.size(); i++) head.get(i).build(headRig, i);
            for (int i = 0; i < body.size(); i++) body.get(i).build(bodyRig, i);
            ModelPart root = LayerDefinition.create(mesh, width, height).bakeRoot();
            ModelPart onHead = root.getChild("head").getChild("rig");
            ModelPart onBody = root.getChild("body").getChild("rig");
            for (int i = 0; i < head.size(); i++) head.get(i).link(onHead, i);
            for (int i = 0; i < body.size(); i++) body.get(i).link(onBody, i);
            return new EntityModel<>(root) {
                @Override
                public void setupAnim(AvatarRenderState state) {
                    // A helmet with ears or tendrils of its own replaces the mob's, like the Rabbit's.
                    onHead.visible = isHead || !MobLookLayer.helmetHeadPiece(state.getData(HelmetUpgradeLayer.UPGRADE));
                    float grow = !isHead && Boolean.TRUE.equals(state.getData(MobLookLayer.HELMET)) ? HELMET_SIZE : 1;
                    onHead.xScale = onHead.yScale = onHead.zScale = grow;
                    onHead.y = HEAD_MIDDLE * (1 - grow);
                    onBody.z = Boolean.TRUE.equals(state.getData(CHESTPLATE)) ? CHESTPLATE_DEPTH : 0;
                    for (Joint joint : head) joint.pose(state);
                    for (Joint joint : body) joint.pose(state);
                }
            };
        }

        /** The player's own head or body, which the game lines up for us, and one part inside it to push off armor. */
        private static PartDefinition rig(MeshDefinition mesh, String limb) {
            return mesh.getRoot().addOrReplaceChild(limb, CubeListBuilder.create(), PartPose.ZERO)
                    .addOrReplaceChild("rig", CubeListBuilder.create(), PartPose.ZERO);
        }
    }

    // --- Drawing -----------------------------------------------------------------------------

    /** The player models that show skins, as opposed to the ones that show armor, which are the same class. */
    private static final Set<PlayerModel> SKINS = Collections.newSetFromMap(new WeakHashMap<>());

    static void addSkin(PlayerModel model) {
        SKINS.add(model);
    }

    /** Hides the player's own head while a mob's is drawn in its place. Runs for every player, so it comes back for the rest. */
    public static void hideHead(PlayerModel model, AvatarRenderState state) {
        if (!SKINS.contains(model)) return;
        boolean replaced = false;
        String mob = state.getData(MobLookLayer.MOB);
        if (mob != null) for (Look look : MobPartShapes.of(mob)) replaced |= look.isHead;
        model.head.visible = !replaced;
    }

    static boolean winged(String mob) {
        for (Look look : MobPartShapes.of(mob)) if (look.hasWings()) return true;
        return false;
    }

    static void submit(String mob, PlayerModel player, PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state) {
        for (Look look : MobPartShapes.of(mob)) {
            if (look.wings && state.chestEquipment.has(DataComponents.GLIDER)) continue;
            Identifier texture = look.cursed != null && Boolean.TRUE.equals(state.getData(MobLookLayer.CURSED)) ? look.cursed : look.texture;
            RenderType type = look.clear ? RenderTypes.entityTranslucent(texture) : RenderTypes.entityCutout(texture);
            ArmorRenderer.submitTransformCopyingModel(player, state, look.model(), state, true, collector.order(1), pose, type,
                    look.glowing ? FULL_LIGHT : light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        }
    }

    // --- Motions -----------------------------------------------------------------------------

    /** Ears: they breathe, flick now and then, blow back when running, bounce with jumps and droop while cursed. */
    static Motion ear() {
        return (j, s, t) -> {
            j.part.zRot += j.side * (0.05f * Mth.sin(t * 0.07f) + 0.4f * flick(t, 97, j.side > 0 ? 0 : 41) + (cursed(s) ? 0.7f : 0));
            j.part.xRot -= running(s) * 0.45f - jump(s) * 0.6f;
        };
    }

    /** Hard parts, like horns: they only shiver a little, with the odd shake of the head. */
    static Motion horn() {
        return (j, s, t) -> {
            j.part.zRot += j.side * 0.015f * Mth.sin(t * 0.06f) + 0.05f * Mth.sin(t * 1.4f) * flick(t, 160, 23);
            j.part.xRot += 0.015f * Mth.cos(t * 0.05f);
        };
    }

    /** A tail: swings side to side, faster and higher when moving, and lifts as the player falls. */
    static Motion tail(double rate, double wide) {
        return tail(rate, wide, 0);
    }

    /** Joint number `link` of a tail that bends. Each one follows the one before it a little late. */
    static Motion tail(double rate, double wide, int link) {
        return (j, s, t) -> {
            float run = running(s);
            float beat = t * (float) rate + s.walkAnimationPos * 0.5f * run - link * 0.7f;
            float swing = Mth.sin(beat) * (float) wide * (1 + run * 0.8f);
            j.part.zRot += swing;
            j.part.yRot += swing * 0.6f;
            float lift = run * 0.45f + jump(s) * 0.5f - (cursed(s) ? 0.35f : 0);
            j.part.xRot += link == 0 ? lift : lift * 0.3f;
        };
    }

    /** Swims up and down instead of side to side, like a dolphin's tail. */
    static Motion fluke(double rate, double high, int link) {
        return (j, s, t) -> {
            float run = running(s);
            j.part.xRot += Mth.sin(t * (float) rate * (1 + run) - link * 0.8f) * (float) high * (1 + run);
        };
    }

    /** Cloth, hair and tentacles hanging down: each waves in its own time and trails behind when moving. */
    static Motion hang(double rate, double wide, int number) {
        return (j, s, t) -> {
            float beat = t * (float) rate + number * 1.7f;
            j.part.zRot += Mth.sin(beat) * (float) wide;
            j.part.xRot += Mth.cos(beat * 0.8f) * (float) wide * 0.7f + running(s) * 0.5f + Math.max(0, jump(s)) * 0.6f;
        };
    }

    /** Swells and shrinks slowly, like breathing. */
    static Motion breathe(double much) {
        return (j, s, t) -> {
            float b = 1 + (float) much * Mth.sin(t * 0.08f);
            j.part.xScale *= b;
            j.part.yScale *= b;
            j.part.zScale *= b;
        };
    }

    /** The Pig's flat, curly tail. It's springy: it bounces with jumps and steps, and every few seconds it goes boing. */
    static Motion curl() {
        return (j, s, t) -> {
            float since = t % 110;
            float boing = Mth.cos(since * 0.9f) * (float) Math.exp(-since / 9) * 0.45f;
            float step = Mth.sin(s.walkAnimationPos * 1.3f) * Math.min(1, s.walkAnimationSpeed) * 0.2f;
            float stretch = 0.05f * Mth.sin(t * 0.12f) + boing + step + jump(s) * 0.5f;
            j.part.yScale *= Mth.clamp(1 + stretch, 0.5f, 1.6f);
            j.part.xScale *= Mth.clamp(1 - stretch * 0.6f, 0.6f, 1.4f);
            j.part.xRot += running(s) * 0.4f + 0.05f * Mth.sin(t * 0.09f);
            j.part.zRot += 0.1f * Mth.sin(t * 0.11f) - (cursed(s) ? 0.5f : 0);
        };
    }

    static final float CRAWLER_SIZE = 0.62f;

    // The body and arms together are a box 16 wide and 4 deep. The crawler goes round it, with rounded corners.
    private static final float CRAWL_SIDE = 8, CRAWL_FRONT = 2, CRAWL_CORNER = 1.5f;

    /**
     * One piece of something crawling round the player's body, `behind` pixels after its head. The path winds up and
     * down as it goes. Every piece works out its own place on it, so a long body bends round the corners.
     */
    static Motion crawl(double behind) {
        return (j, s, t) -> {
            boolean chestplate = Boolean.TRUE.equals(s.getData(CHESTPLATE));
            float armor = chestplate ? 1 : 0;
            // It scuttles: fast, slow, fast. Walking hurries it along.
            float along = t * 0.36f + 3 * Mth.sin(t * 0.11f) + s.walkAnimationPos * 0.8f - (float) behind * CRAWLER_SIZE;
            float[] at = corner(along, CRAWL_SIDE + armor, CRAWL_FRONT + armor);
            float x = at[0], z = at[1], outX = at[2], outZ = at[3];
            float climb = 3.8f * 0.062f * Mth.cos(along * 0.062f);
            j.part.x = x;
            j.part.y = 6.2f + 3.8f * Mth.sin(along * 0.062f);
            j.part.z = z - (chestplate ? CHESTPLATE_DEPTH : 0); // the parts on the back are already pushed out

            // Its back faces away from the body and its head faces along the path. Which way round is "sideways" to that?
            float length = Mth.sqrt(1 + climb * climb);
            float headX = -outZ / length, headY = climb / length, headZ = outX / length;
            float backX = -outX, backZ = -outZ; // the model's +y, toward the body
            float tailX = -headX, tailY = -headY, tailZ = -headZ; // the model's +z
            float sideX = -backZ * tailY, sideY = backZ * tailX - backX * tailZ, sideZ = backX * tailY;
            j.part.xRot = (float) Mth.atan2(backZ, tailZ);
            j.part.yRot = (float) Math.asin(Mth.clamp(-sideZ, -1, 1));
            j.part.zRot = (float) Mth.atan2(sideY, sideX);
        };
    }

    /** A point some way along a rounded box seen from above: x, z, and which way is straight out from there. */
    private static float[] corner(float along, float halfWide, float halfDeep) {
        float r = CRAWL_CORNER, wide = 2 * (halfWide - r), deep = 2 * (halfDeep - r), turn = Mth.HALF_PI * r;
        float left = Mth.positiveModulo(along, 2 * (wide + deep + 2 * turn));
        // Start on the front, going round by way of the player's left. Quarter by quarter: a side, then a corner.
        float outX = 0, outZ = -1;
        float x = -wide / 2, z = -halfDeep;
        for (int quarter = 0; ; quarter++) {
            float side = quarter % 2 == 0 ? wide : deep;
            float goX = -outZ, goZ = outX;
            if (left < side) return new float[] {x + goX * left, z + goZ * left, outX, outZ};
            left -= side;
            x += goX * side;
            z += goZ * side;
            if (left < turn) {
                float a = left / r, sin = Mth.sin(a), cos = Mth.cos(a);
                return new float[] {x + goX * r * sin - outX * r * (1 - cos), z + goZ * r * sin - outZ * r * (1 - cos),
                        outX * cos + goX * sin, outZ * cos + goZ * sin};
            }
            left -= turn;
            x += goX * r - outX * r;
            z += goZ * r - outZ * r;
            outX = goX;
            outZ = goZ;
        }
    }

    /** A head on top of the player's: looks about a little, by itself. */
    static Motion nod() {
        return (j, s, t) -> {
            j.part.xRot += 0.04f * Mth.sin(t * 0.07f);
            j.part.zRot += 0.02f * Mth.sin(t * 0.05f) + 0.06f * Mth.sin(t * 0.9f) * flick(t, 150, 60);
        };
    }

    /** Jelly standing on the neck: it quivers, wobbles now and then, and squashes when the player lands. */
    static Motion jelly() {
        return (j, s, t) -> {
            float since = t % 90;
            float wobble = since < 26 ? Mth.sin(since * 0.75f) * (float) Math.exp(-since / 8) * 0.16f : 0;
            float squash = wobble + 0.03f * Mth.sin(t * 0.15f) + jump(s) * 0.3f + Mth.sin(s.walkAnimationPos * 1.3f) * running(s) * 0.06f;
            j.part.yScale *= 1 + squash;
            j.part.xScale *= 1 - squash * 0.5f;
            j.part.zScale *= 1 - squash * 0.5f;
        };
    }

    /**
     * One slab of a magma cube for a head, `below` slabs up from the neck. They lie shut, breathe a little, and come
     * apart whenever the player is off the ground.
     */
    static Motion slab(int below) {
        return (j, s, t) -> j.part.y -= below * MagmaShape.GAP * slabsOpen(s, t);
    }

    /** The glowing middle of it, which grows into the space. */
    static Motion core(double middle) {
        return (j, s, t) -> {
            float open = slabsOpen(s, t);
            float grown = 1 + 0.6f * open, taller = 1 + 1.6f * open;
            j.part.xScale *= grown;
            j.part.yScale *= taller;
            j.part.zScale *= grown;
            j.part.y += (float) middle * (1 - taller) - 3.5f * MagmaShape.GAP * open;
        };
    }

    private static float slabsOpen(AvatarRenderState state, float t) {
        float air = Mth.clamp((Math.abs(jump(state)) - 0.06f) * 2.4f, 0, 1);
        return cursed(state) ? 0 : Math.max(air, 0.07f + 0.05f * Mth.sin(t * 0.1f));
    }

    /**
     * A wing, folded at rest and beating in flight. Angles are for the left wing and mirror on the right: roll is
     * how far it's turned down from straight out, sweep is how far it points behind.
     */
    static Motion wing(double foldRoll, double foldSweep, double openRoll, double openSweep, double beat) {
        return (j, s, t) -> {
            float open = open(s);
            float up = data(s, MobLookLayer.FLAP_UP) * (float) beat;
            // Folded wings settle and give a shuffle now and then.
            float idle = 0.04f * Mth.sin(t * 0.08f) - 0.22f * Math.abs(Mth.sin(t * 0.9f)) * flick(t, 130, 17);
            float roll = Mth.lerp(open, (float) foldRoll + idle, (float) openRoll - up);
            float sweep = Mth.lerp(open, (float) foldSweep - idle * 0.5f, (float) openSweep);
            j.part.zRot += j.side * roll;
            j.part.yRot -= j.side * sweep;
        };
    }

    /** The outer half of a wing: folded back against the first half, and a beat behind it in flight. */
    static Motion wingTip(double foldRoll) {
        return (j, s, t) -> j.part.zRot += j.side * Mth.lerp(open(s), (float) foldRoll + 0.05f * Mth.sin(t * 0.08f + 0.6f),
                -data(s, MobLookLayer.FLAP_TIP) * 0.8f);
    }

    /** Eyes that blink shut every few seconds. */
    static Motion blink() {
        return (j, s, t) -> {
            float shut = flick(t, 83, 0);
            j.part.yScale *= 1 - 0.75f * shut;
            j.part.y += shut;
        };
    }

    /** A throat that puffs out for a moment, then rests. */
    static Motion croak() {
        return (j, s, t) -> {
            float since = t % 140;
            float puff = since < 40 ? Math.abs(Mth.sin(since * Mth.PI / 20)) : 0;
            j.part.xScale *= 1 + puff * 0.25f;
            j.part.yScale *= 1 + puff * 1.2f;
            j.part.zScale *= 1 + puff * 0.9f;
        };
    }

    /** Dry wood: still, then a sudden creak to a new angle. */
    static Motion creak() {
        return (j, s, t) -> {
            float since = t % 70;
            float jolt = since < 8 ? Mth.sin(since * 2.4f) * (1 - since / 8) : 0;
            j.part.zRot += j.side * (0.03f * Mth.sin(t * 0.04f) + jolt * 0.16f);
            j.part.yRot += jolt * 0.1f;
        };
    }

    // --- What the player is doing ----------------------------------------------------------------

    private static float data(AvatarRenderState state, RenderStateDataKey<Float> key) {
        Float value = state.getData(key);
        return value == null ? 0 : value;
    }

    private static float open(AvatarRenderState state) {
        return data(state, MobLookLayer.WINGS_OPEN);
    }

    private static boolean cursed(AvatarRenderState state) {
        return Boolean.TRUE.equals(state.getData(MobLookLayer.CURSED));
    }

    /** 0 standing still, 1 at a sprint. */
    private static float running(AvatarRenderState state) {
        return Mth.clamp(data(state, MobLookLayer.SPEED) / 0.28f, 0, 1);
    }

    /** Springs up when falling and down when rising, and wobbles back. About -0.7 to 0.9. */
    private static float jump(AvatarRenderState state) {
        return -data(state, MobLookLayer.EAR_JUMP);
    }

    /** 0 nearly always, and a quick bump to 1 and back once every `every` ticks. */
    private static float flick(float t, int every, int offset) {
        float since = (t + offset) % every;
        return since < 8 ? Mth.sin(since * Mth.PI / 8) : 0;
    }
}
