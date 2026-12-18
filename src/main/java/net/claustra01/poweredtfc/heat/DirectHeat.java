package net.claustra01.poweredtfc.heat;

import net.dries007.tfc.common.component.heat.HeatCapability;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class DirectHeat {
    private DirectHeat() {
    }

    public static void supplyAbove(BlockEntity burner, float temperature) {
        Level level = burner.getLevel();
        if (level == null || level.isClientSide() || temperature <= 0) {
            return;
        }
        HeatCapability.provideHeatTo(level, burner.getBlockPos().above(), Direction.DOWN, temperature);
    }
}
