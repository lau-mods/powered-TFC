package net.claustra01.poweredtfc.compat.createlowheated;

import net.claustra01.poweredtfc.config.PoweredTFCConfig;
import net.claustra01.poweredtfc.heat.DirectHeat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import zeh.createlowheated.content.processing.basicburner.BasicBurnerBlock;

public final class BasicBurnerSupply {
    public static void supplyHeat(Level level, BlockPos pos) {
        BlockEntity burner = level.getBlockEntity(pos);
        if (burner == null || !BasicBurnerBlock.getLitOf(level.getBlockState(pos))) {
            return;
        }
        DirectHeat.supplyAbove(burner, PoweredTFCConfig.BASIC_BURNER_HEAT.get());
    }

    private BasicBurnerSupply() {
    }
}
