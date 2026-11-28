package com.reality.mobcraft.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

public class GloamwalkerModel extends EntityModel<GloamwalkerRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart leftArm;
    private final ModelPart rightArm;
    private final ModelPart leftLeg;
    private final ModelPart rightLeg;
    private final ModelPart lantern;
    private final ModelPart[] shards = new ModelPart[5];

    public GloamwalkerModel(ModelPart root) {
        super(root);
        ModelPart top = root.getChild("root");
        this.body = top.getChild("body");
        this.head = top.getChild("head");
        this.leftArm = top.getChild("left_arm");
        this.rightArm = top.getChild("right_arm");
        this.leftLeg = top.getChild("left_leg");
        this.rightLeg = top.getChild("right_leg");
        this.lantern = this.rightArm.getChild("lantern");

        for (int i = 0; i < this.shards.length; i++) {
            this.shards[i] = this.body.getChild("s" + i);
        }
    }

    public void setupAnim(GloamwalkerRenderState s) {
        super.setupAnim(s);
        float t = s.walkAnimationPos * 0.5F;
        float sp = Math.min(1.0F, s.walkAnimationSpeed);
        float c = Mth.cos(t) * sp;
        this.leftLeg.xRot += c * 0.7F;
        this.rightLeg.xRot -= c * 0.7F;
        this.leftArm.xRot -= c * 0.45F;
        this.rightArm.xRot += c * 0.45F;
        this.head.yRot = this.head.yRot + Mth.clamp(s.yRot, -70.0F, 70.0F) * (float) (Math.PI / 180.0);
        this.head.xRot = this.head.xRot + s.xRot * (float) (Math.PI / 180.0);
        this.body.zRot = this.body.zRot + Mth.sin(s.ageInTicks * 0.05F) * 0.03F;

        for (int i = 0; i < this.shards.length; i++) {
            this.shards[i].xRot = this.shards[i].xRot + Mth.sin(s.ageInTicks * 0.3F + i) * 0.03F;
        }

        this.lantern.xRot = this.lantern.xRot - (this.rightArm.xRot - Mth.sin(s.ageInTicks * 0.09F) * 0.12F);
        this.lantern.zRot = this.lantern.zRot - this.rightArm.zRot;
        this.lantern.visible = !s.creepy;
        if (s.creepy) {
            this.leftArm.xRot -= 0.9F;
            this.rightArm.xRot -= 0.9F;
            this.leftArm.zRot -= 0.25F;
            this.rightArm.zRot += 0.25F;
            this.head.xRot += 0.2F;

            for (int i = 0; i < this.shards.length; i++) {
                this.shards[i].xRot = this.shards[i].xRot + Mth.sin(s.ageInTicks * 1.7F + i) * 0.08F;
            }
        }
    }
}
