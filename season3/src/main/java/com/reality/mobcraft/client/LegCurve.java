package com.reality.mobcraft.client;

import net.minecraft.world.phys.Vec3;

/**
 * The shape of one spider leg: four bones from the hip to the foot that curl like a finger. The
 * second joint does most of the bending, which gives the high knee and the foot that comes down
 * nearly straight. Only the amount of curl changes with distance, so the leg never snaps from one
 * shape to another.
 */
final class LegCurve {

    /** Bone lengths in blocks for a full-size player, hip first. */
    static final double[] BONES = {0.5, 0.95, 0.85, 0.55};
    static final double LENGTH = 2.85;

    /** How much each joint bends compared to the others. */
    private static final double[] BEND = {0.6, 1.0, 0.35};
    private static final double MAX_CURL = 1.9;
    private static final int HALVINGS = 14;

    private LegCurve() {}

    /** The five points of the leg, hip first. The knees stick out toward the pole. */
    static Vec3[] solve(Vec3 hip, Vec3 foot, Vec3 pole, double scale) {
        Vec3 to = foot.subtract(hip);
        double distance = to.length() / scale;
        Vec3 dir = distance < 1.0E-3 ? new Vec3(0, -1, 0) : to.normalize();
        Vec3 out = pole.subtract(dir.scale(pole.dot(dir)));
        out = out.lengthSqr() < 1.0E-6 ? dir.cross(new Vec3(0.3, 0, 1)).normalize() : out.normalize();

        // More curl always brings the foot closer, so halving the range finds the right amount.
        double low = 0;
        double high = MAX_CURL;
        for (int i = 0; i < HALVINGS; i++) {
            double curl = (low + high) / 2;
            double[] end = points(curl)[BONES.length];
            if (Math.hypot(end[0], end[1]) > distance) low = curl; else high = curl;
        }
        double[][] flat = points((low + high) / 2);
        double[] end = flat[BONES.length];
        double reach = Math.max(1.0E-6, Math.hypot(end[0], end[1]));
        double cos = end[0] / reach;
        double sin = -end[1] / reach;
        Vec3[] joints = new Vec3[flat.length];
        for (int i = 0; i < flat.length; i++) {
            double along = flat[i][0] * cos - flat[i][1] * sin;
            double away = flat[i][0] * sin + flat[i][1] * cos;
            joints[i] = hip.add(dir.scale(along * scale)).add(out.scale(away * scale));
        }
        return joints;
    }

    /** The curled leg laid out flat, starting straight along x and bending down. */
    private static double[][] points(double curl) {
        double[][] points = new double[BONES.length + 1][2];
        double angle = 0;
        for (int i = 0; i < BONES.length; i++) {
            if (i > 0) angle -= curl * BEND[i - 1];
            points[i + 1][0] = points[i][0] + Math.cos(angle) * BONES[i];
            points[i + 1][1] = points[i][1] + Math.sin(angle) * BONES[i];
        }
        return points;
    }
}
