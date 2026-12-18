package net.claustra01.poweredtfc.heat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

public final class OptionalBurnerHeat {
    public static boolean isBlock(Level level, BlockPos pos, ResourceLocation blockId) {
        return BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).equals(blockId);
    }

    private OptionalBurnerHeat() {
    }
}
