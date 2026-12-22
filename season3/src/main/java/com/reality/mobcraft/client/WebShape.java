package com.reality.mobcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The Spider's web as real strands of silk, each one a thin box. The flat web is spokes out from the
 * middle with rings that sag between them, and it can be drawn half finished, the way the legs weave it:
 * the right claw does the right half and the left claw the left half.
 */
final class WebShape {

    static final int SPOKES = 8;
    static final int RINGS = 4;

    private static final Identifier SILK = Identifier.withDefaultNamespace("textures/block/snow.png");
    private static final Identifier FINE_SILK = Identifier.withDefaultNamespace("textures/block/cobweb.png");
    private static final int COLOR = 0xFFF2F5FA;
    private static final double SAG = 0.84;            // how far the middle of a ring's piece hangs in
    private static final double OUTER = 0.93;          // the last ring, along the spokes
    // Not quite even, so it looks made and not printed.
    private static final double[] LENGTHS = {1, 0.94, 1.04, 0.97, 1.02, 0.95, 1.03, 0.92};
    // Spokes counted round from the right. Each claw does these in turn.
    private static final int[] RIGHT_SPOKES = {0, 1, 7, 2};
    private static final int[] LEFT_SPOKES = {4, 3, 5, 6};

    record Strand(Vec3 from, Vec3 to, double thick) {}

    /** A patch of fine silk between four corners. */
    record Sheet(Vec3 a, Vec3 b, Vec3 c, Vec3 d) {}

    private WebShape() {}

    /**
     * A web in the XY plane, facing +Z.
     *
     * @param spokes how many spoke lengths each claw has laid, up to 4
     * @param rings  how many rings are done, up to RINGS
     * @param cup    how far the rim trails behind the middle
     */
    static List<Strand> flat(double radius, double spokes, double rings, double cup) {
        List<Strand> web = new ArrayList<>();
        double thick = 0.035 * radius + 0.008;
        for (int i = 0; i < 4; i++) {
            double laid = Mth.clamp(spokes - i, 0, 1);
            if (laid <= 0) break;
            for (int spoke : new int[]{RIGHT_SPOKES[i], LEFT_SPOKES[i]}) {
                Vec3 half = at(spoke, 0.5 * laid, radius, cup);
                web.add(new Strand(Vec3.ZERO, half, thick * 1.25));
                web.add(new Strand(half, at(spoke, laid, radius, cup), thick * 1.1));
            }
        }
        for (int ring = 0; ring < RINGS; ring++) {
            double laid = Mth.clamp(rings - ring, 0, 1) * 4;
            for (int piece = 0; piece < 4 && laid > piece; piece++) {
                double part = Math.min(1, laid - piece);
                // The first ring goes up from the bottom, the next one down from the top, and so on.
                int low = ring % 2 == 0 ? piece : 4 - piece;
                int next = ring % 2 == 0 ? piece + 1 : 3 - piece;
                piece(web, 6 + low, 6 + next, ring, part, radius, cup, thick);
                piece(web, 6 - low, 6 - next, ring, part, radius, cup, thick);
            }
        }
        return web;
    }

    /** One ring's piece between two spokes, or the start of it. */
    private static void piece(List<Strand> web, int spoke, int next, int ring, double part, double radius, double cup, double thick) {
        double out = ringOut(ring);
        Vec3 from = at(spoke, out, radius, cup);
        Vec3 to = at(next, out, radius, cup);
        Vec3 middle = from.lerp(to, 0.5).multiply(SAG, SAG, 1);
        web.add(new Strand(from, part >= 0.5 ? middle : from.lerp(middle, part * 2), thick));
        if (part > 0.5) web.add(new Strand(middle, middle.lerp(to, part * 2 - 1), thick));
    }

    private static double ringOut(int ring) {
        return OUTER * (ring + 1) / RINGS;
    }

    private static Vec3 at(int spoke, double out, double radius, double cup) {
        int i = Math.floorMod(spoke, SPOKES);
        double angle = Math.PI * 2 * i / SPOKES;
        double r = out * LENGTHS[i] * radius;
        return new Vec3(Math.cos(angle) * r, Math.sin(angle) * r, -cup * out * out);
    }

    /** Where a claw is on the web while it lays its spokes: out along one, then back to the middle. */
    static Vec3 spokeClaw(boolean right, double spokes, double radius) {
        int i = Math.min(3, (int) spokes);
        double part = Math.min(1, spokes - i);
        double out = part < STRETCH ? part / STRETCH : 1 - (part - STRETCH) / (1 - STRETCH) * 0.8;
        return at((right ? RIGHT_SPOKES : LEFT_SPOKES)[i], out, radius, 0);
    }

    static final double STRETCH = 0.7;                 // the part of a spoke's time spent going out

    /** And while it lays the rings: up its own side, then down again on the next one out. */
    static Vec3 ringClaw(boolean right, double rings, double radius) {
        int ring = Math.min(RINGS - 1, (int) rings);
        double part = Math.min(1, rings - ring);
        double angle = -Math.PI / 2 + Math.PI * (ring % 2 == 0 ? part : 1 - part);
        double r = Mth.lerp(part, ring == 0 ? 0.2 : ringOut(ring - 1), ringOut(ring));
        r = Mth.lerp(Math.min(1, part * 5), r, ringOut(ring)) * radius;
        return new Vec3(Math.cos(angle) * r * (right ? 1 : -1), Math.sin(angle) * r, 0);
    }

    static void draw(List<Strand> web, PoseStack pose, SubmitNodeCollector collector, int light) {
        if (web.isEmpty()) return;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(SILK), (at, buffer) -> {
            for (Strand strand : web) box(at, buffer, strand, light);
        });
    }

    static void drawSheets(List<Sheet> sheets, PoseStack pose, SubmitNodeCollector collector, int light) {
        if (sheets.isEmpty()) return;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(FINE_SILK), (at, buffer) -> {
            for (Sheet sheet : sheets) {
                // One for each side, a hair apart. The game lights a face's back as if it pointed the other way.
                Vec3 gap = sheet.b.subtract(sheet.a).cross(sheet.d.subtract(sheet.a)).normalize().scale(0.004);
                quad(at, buffer, light, gap, sheet.a, sheet.b, sheet.c, sheet.d);
                quad(at, buffer, light, gap.scale(-1), sheet.d, sheet.c, sheet.b, sheet.a);
            }
        });
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int light, Vec3 shift, Vec3... corners) {
        Vector3f up = pose.transformNormal(0, 1, 0, new Vector3f());
        for (int i = 0; i < 4; i++) {
            Vector3f spot = pose.pose().transformPosition(corners[i].add(shift).toVector3f());
            buffer.addVertex(spot.x, spot.y, spot.z, COLOR, i == 0 || i == 3 ? 0 : 1, i < 2 ? 1 : 0, OverlayTexture.NO_OVERLAY, light, up.x, up.y, up.z);
        }
    }

    /** The four long sides. The ends are always tucked into another strand. */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, Strand strand, int light) {
        Vector3f along = strand.to.subtract(strand.from).toVector3f();
        if (along.lengthSquared() < 1.0E-6f) return;
        along.normalize();
        Vector3f side = Math.abs(along.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
        side.cross(along).normalize();
        Vector3f other = new Vector3f(along).cross(side);
        float half = (float) strand.thick / 2;
        Vector3f from = strand.from.toVector3f();
        Vector3f to = strand.to.toVector3f();
        for (int i = 0; i < 4; i++) {
            Vector3f out = i % 2 == 0 ? new Vector3f(side) : new Vector3f(other);
            if (i >= 2) out.negate();
            Vector3f across = new Vector3f(along).cross(out);
            // Mostly lit from above whichever way it faces, or thin silk goes dark on its shady sides.
            Vector3f normal = pose.normal().transform(new Vector3f(out));
            normal.add(0, 2, 0).normalize();
            corner(pose, buffer, from, out, across, half, half, 0, 1, light, normal);
            corner(pose, buffer, to, out, across, half, half, 1, 1, light, normal);
            corner(pose, buffer, to, out, across, half, -half, 1, 0, light, normal);
            corner(pose, buffer, from, out, across, half, -half, 0, 0, light, normal);
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vector3f end, Vector3f out, Vector3f across, float up, float over,
                               float u, float v, int light, Vector3f normal) {
        Vector3f spot = new Vector3f(out).mul(up).add(new Vector3f(across).mul(over)).add(end);
        pose.pose().transformPosition(spot);
        buffer.addVertex(spot.x, spot.y, spot.z, COLOR, u, v, OverlayTexture.NO_OVERLAY, light, normal.x, normal.y, normal.z);
    }
}
