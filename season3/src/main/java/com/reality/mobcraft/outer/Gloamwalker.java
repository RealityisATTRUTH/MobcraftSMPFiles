package com.reality.mobcraft.outer;

import com.reality.mobcraft.MobCraft;
import com.reality.mobcraft.compat.MobAttributes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public class Gloamwalker extends Enderman {
    public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, MobCraft.id("gloamwalker"));
    public static final EntityType<Gloamwalker> TYPE = Registry.register(
        BuiltInRegistries.ENTITY_TYPE,
        KEY,
        Builder.of(Gloamwalker::new, MobCategory.MONSTER).sized(0.6F, 3.3F).eyeHeight(2.95F).clientTrackingRange(8).notInPeaceful().build(KEY)
    );

    public Gloamwalker(EntityType<? extends Enderman> type, Level level) {
        super(type, level);
    }

    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder createAttributes() {
        return Enderman.createAttributes().add(Attributes.MAX_HEALTH, 50.0).add(Attributes.ATTACK_DAMAGE, 8.0);
    }

    public static void register() {
        MobAttributes.register(TYPE, Gloamwalker::createAttributes);
    }

    @Override
    public float getVoicePitch() {
        return 0.7F;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide() && this.getRandom().nextInt(900) == 0) {
            BlockPos at = this.blockPosition().offset(this.getRandom().nextInt(3) - 1, 0, this.getRandom().nextInt(3) - 1);
            if (this.level().getBlockState(at).isAir() && OuterBlocks.isGround(this.level().getBlockState(at.below()))) {
                Block flower = this.getRandom().nextBoolean() ? OuterBlocks.GLOAMBLOOM : OuterBlocks.DUSKBLOOM;
                this.level().setBlock(at, flower.defaultBlockState(), 3);
            }
        }
    }
}
