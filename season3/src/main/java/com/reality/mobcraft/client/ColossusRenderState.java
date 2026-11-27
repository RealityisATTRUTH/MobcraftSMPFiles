package com.reality.mobcraft.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class ColossusRenderState extends LivingEntityRenderState {
    public float slam = -1.0F;
    public float spin;
    public float swing;
    public int move;
    public float moveTick;
    public int chainArm;
    public float chainOut;
    public double chainX;
    public double chainY;
    public double chainZ;
}
