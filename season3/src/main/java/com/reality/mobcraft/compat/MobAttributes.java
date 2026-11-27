package com.reality.mobcraft.compat;

import java.util.function.Supplier;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;

public final class MobAttributes {
    private MobAttributes() {
    }

    public static void register(EntityType<? extends LivingEntity> type, Supplier<Builder> attributes) {
        FabricDefaultAttributeRegistry.register(type, attributes.get());
    }
}
