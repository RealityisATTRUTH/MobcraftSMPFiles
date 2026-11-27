package com.reality.mobcraft.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

public class ColossusModel extends EntityModel<ColossusRenderState> {
    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart crown;
    private final ModelPart core;
    private final ModelPart cloak;
    private final ModelPart leftArm;
    private final ModelPart rightArm;
    private final ModelPart leftFore;
    private final ModelPart rightFore;
    private final ModelPart leftHand;
    private final ModelPart rightHand;
    private final ModelPart leftLeg;
    private final ModelPart rightLeg;
    private final ModelPart leftShin;
    private final ModelPart rightShin;
    private final List<ModelPart> fingers = new ArrayList<>();

    public ColossusModel(ModelPart root) {
        super(root);
        ModelPart top = root.getChild("root");
        this.body = top.getChild("body");
        this.head = this.body.getChild("head");
        this.jaw = this.head.getChild("jaw");
        this.crown = this.head.getChild("crown");
        this.core = this.body.getChild("core");
        this.cloak = this.body.getChild("cloak");
        this.leftArm = this.body.getChild("left_arm");
        this.rightArm = this.body.getChild("right_arm");
        this.leftFore = this.leftArm.getChild("forearm");
        this.rightFore = this.rightArm.getChild("forearm");
        this.leftHand = this.leftFore.getChild("hand");
        this.rightHand = this.rightFore.getChild("hand");
        this.leftLeg = top.getChild("left_leg");
        this.rightLeg = top.getChild("right_leg");
        this.leftShin = this.leftLeg.getChild("shin");
        this.rightShin = this.rightLeg.getChild("shin");

        for (ModelPart hand : List.of(this.leftHand, this.rightHand)) {
            for (String f : List.of("f0", "f1", "f2", "f3", "thumb")) {
                this.fingers.add(hand.getChild(f));
            }
        }
    }

    public void setupAnim(ColossusRenderState s) {
        super.setupAnim(s);
        float age = s.ageInTicks;
        float t = s.walkAnimationPos * 0.45F;
        float sp = Math.min(1.0F, s.walkAnimationSpeed * 1.4F);
        float c = Mth.cos(t) * sp;
        this.leftLeg.xRot += c * 0.55F;
        this.rightLeg.xRot -= c * 0.55F;
        this.leftShin.xRot = this.leftShin.xRot + Math.max(0.0F, -Mth.sin(t)) * 0.7F * sp;
        this.rightShin.xRot = this.rightShin.xRot + Math.max(0.0F, Mth.sin(t)) * 0.7F * sp;
        this.leftArm.xRot -= c * 0.4F;
        this.rightArm.xRot += c * 0.4F;
        this.leftFore.xRot = this.leftFore.xRot - Math.max(0.0F, c) * 0.25F;
        this.rightFore.xRot = this.rightFore.xRot - Math.max(0.0F, -c) * 0.25F;
        this.body.y = this.body.y + Math.abs(Mth.sin(t)) * 1.4F * sp;
        this.body.yRot = this.body.yRot + Mth.sin(t) * 0.07F * sp;
        this.body.zRot = this.body.zRot + Mth.sin(t) * 0.04F * sp;
        this.body.xRot = this.body.xRot + Mth.sin(age * 0.05F) * 0.025F;
        this.head.yRot = this.head.yRot + Mth.clamp(s.yRot, -55.0F, 55.0F) * (float) (Math.PI / 180.0) * 0.75F;
        this.head.xRot = this.head.xRot + Mth.clamp(s.xRot, -30.0F, 12.0F) * (float) (Math.PI / 180.0) * 0.35F;
        this.head.zRot = this.head.zRot + (Mth.sin(age * 0.037F) * 0.1F + (Mth.sin(age * 0.9F) > 0.97F ? 0.12F : 0.0F));
        this.jaw.xRot = this.jaw.xRot + (Mth.sin(age * 0.06F) * 0.1F + Mth.sin(age * 0.7F) * 0.02F);

        for (int i = 0; i < this.fingers.size(); i++) {
            ModelPart var10000 = this.fingers.get(i);
            var10000.xRot = var10000.xRot + Mth.sin(age * 0.11F + i * 1.3F) * 0.1F;
        }

        this.cloak.xRot = this.cloak.xRot + (Mth.sin(age * 0.08F) * 0.05F + sp * 0.3F);
        float sw = Mth.sin(s.swing * (float) Math.PI);
        this.rightArm.xRot -= sw * 1.7F;
        this.rightArm.zRot += sw * 0.6F;
        this.rightFore.xRot -= sw * 0.5F;
        if (s.slam >= 0.0F) {
            float p = s.slam;
            float impact = 20.0F;
            float raise;
            if (p < impact - 4.0F) {
                raise = smooth(p / (impact - 4.0F));
            } else if (p < impact) {
                raise = 1.0F - (p - (impact - 4.0F)) / 4.0F;
            } else {
                raise = 0.0F;
            }

            float after = p >= impact ? 1.0F - (p - impact) / (34.0F - impact) : 0.0F;
            this.body.xRot += -0.3F * raise + 0.4F * after;
            this.body.y += 2.5F * after;
            this.leftArm.xRot -= 2.8F * raise;
            this.rightArm.xRot -= 2.8F * raise;
            this.leftArm.zRot -= 0.3F * raise;
            this.rightArm.zRot += 0.3F * raise;
            this.leftFore.xRot -= 0.6F * raise;
            this.rightFore.xRot -= 0.6F * raise;
            this.head.xRot -= 0.3F * raise;
            this.jaw.xRot += 0.25F * raise;
        }

        this.crown.y = this.crown.y + Mth.sin(age * 0.08F) * 0.3F;
        this.crown.yRot = age * 0.008F + (s.spin > 0.0F ? smooth(s.spin) * (float) (Math.PI * 2) * 2.0F : 0.0F);
        float beat = (float)Math.pow(Math.max(0.0F, Mth.sin(age * 0.22F)), 6.0);
        this.core.yRot += age * 0.04F;
        this.core.xRot += age * 0.025F;
        this.core.xScale = this.core.yScale = this.core.zScale = 1.0F + 0.25F * beat;
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }
}
