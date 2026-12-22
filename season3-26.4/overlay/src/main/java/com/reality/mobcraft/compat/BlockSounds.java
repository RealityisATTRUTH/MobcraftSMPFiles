package com.reality.mobcraft.compat;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import java.util.Optional;

/** Since 26.4 a block's sounds come as a set, and any of them can be missing. A missing one is silent. */
public final class BlockSounds {

    private static final SoundEvent SILENCE = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace("intentionally_empty"));

    private BlockSounds() {}

    public static SoundEvent of(Optional<Holder<SoundEvent>> sound) {
        return sound.map(Holder::value).orElse(SILENCE);
    }
}
