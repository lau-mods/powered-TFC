package net.claustra01.poweredtfc.compat.moreburners;

import net.claustra01.poweredtfc.heat.DirectHeat;
import net.dragonegg.moreburners.content.block.entity.ElectricBurnerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class ElectricBurnerSupply {
    public static void supplyHeat(Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof ElectricBurnerBlockEntity burner)) {
            return;
        }
        boolean upgraded = burner.getUpgradedFromBlock();
        double maxHeat = upgraded ? ElectricBurnerBlockEntity.UPGRADED_MAX_HEAT
            : ElectricBurnerBlockEntity.MAX_HEAT;
        if (maxHeat <= 0) {
            return;
        }
        float temperature = ElectricBurnerHeat.computeTemperature(burner.heat, maxHeat, upgraded,
            level.getBestNeighborSignal(pos));
        if (temperature > 0) {
            DirectHeat.supplyAbove(burner, temperature);
        }
    }

    private ElectricBurnerSupply() {
    }
}
