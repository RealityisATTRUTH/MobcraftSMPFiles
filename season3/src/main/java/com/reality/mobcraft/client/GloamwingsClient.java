package com.reality.mobcraft.client;

import com.reality.mobcraft.outer.Gloamwings;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

public final class GloamwingsClient {
    private static final double FLAP_LIFT = 0.62;
    private static final double GLIDE_SINK = -0.12;
    private static final double GLIDE_PUSH = 0.03;
    private static final double GLIDE_TOP = 0.42;
    private static final int HOLD_TO_HOVER = 5;
    private static int stamina = 120;
    private static int held;
    private static int air;
    private static boolean wasDown;
    private static boolean shown;

    private GloamwingsClient() {
    }

    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p != null && !mc.isPaused()) {
            boolean clicked = false;

            while (mc.options.keyJump.consumeClick()) {
                clicked = true;
            }

            boolean jump = mc.options.keyJump.isDown();
            boolean pressed = !wasDown && (clicked || jump);
            wasDown = jump;
            boolean grounded = p.isSpectator()
                || p.onGround()
                || p.isInWater()
                || p.onClimbable()
                || p.isPassenger()
                || p.getAbilities().flying
                || p.isFallFlying();
            if (!grounded && Gloamwings.worn(p)) {
                air++;
                held = jump ? held + 1 : 0;
                Vec3 v = p.getDeltaMovement();
                double vx = v.x;
                double vy = v.y;
                double vz = v.z;
                if (pressed && air > 2 && stamina >= 15) {
                    vy = Math.max(vy, 0.62);
                    stamina -= 15;
                    p.playSound(SoundEvents.ENDER_DRAGON_FLAP, 0.35F, 1.6F + p.getRandom().nextFloat() * 0.2F);
                } else if (held > 5 && stamina > 0) {
                    vy = vy > 0.0 ? vy * 0.5 : 0.0;
                    vx *= 0.85;
                    vz *= 0.85;
                    stamina--;
                } else {
                    if (!p.isShiftKeyDown() && vy < -0.12) {
                        vy = -0.12;
                    }

                    if (mc.options.keyUp.isDown()) {
                        Vec3 look = p.getLookAngle();
                        double lx = look.x;
                        double lz = look.z;
                        double n = Math.hypot(lx, lz);
                        if (n > 1.0E-4) {
                            vx += lx / n * 0.03;
                            vz += lz / n * 0.03;
                        }

                        double speed = Math.hypot(vx, vz);
                        if (speed > 0.42) {
                            vx *= 0.42 / speed;
                            vz *= 0.42 / speed;
                        }
                    }
                }

                p.setDeltaMovement(vx, vy, vz);
                p.resetFallDistance();
                int bars = 10;
                int full = (int)Math.ceil(stamina * bars / 120.0);
                overlay(
                    p,
                    Component.literal("Gloamwings ")
                        .withStyle(ChatFormatting.LIGHT_PURPLE)
                        .append(Component.literal("■".repeat(full)).withStyle(ChatFormatting.DARK_PURPLE))
                        .append(Component.literal("■".repeat(bars - full)).withStyle(ChatFormatting.DARK_GRAY))
                );
                shown = true;
            } else {
                if (grounded) {
                    stamina = Math.min(120, stamina + 6);
                }

                held = 0;
                air = 0;
                if (shown && stamina >= 120) {
                    overlay(p, Component.empty());
                    shown = false;
                }
            }
        }
    }

    private static void overlay(LocalPlayer p, Component text) {
        p.sendOverlayMessage(text);
    }
}
