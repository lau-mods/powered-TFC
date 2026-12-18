package net.claustra01.poweredtfc.gametest;

import net.dragonegg.moreburners.content.block.ElectricBurnerBlock;
import net.dragonegg.moreburners.content.block.entity.ElectricBurnerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class MoreBurnersTestSupport {
    public static boolean setUpgraded(Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof ElectricBurnerBlockEntity burner)) {
            return false;
        }
        burner.setUpgrade(true);
        BlockState state = level.getBlockState(pos);
        if (state.hasProperty(ElectricBurnerBlock.UPGRADED)) {
            level.setBlockAndUpdate(pos, state.setValue(ElectricBurnerBlock.UPGRADED, true));
        }
        return burner.getUpgradedFromBlock();
    }

    public static void setCharge(Level level, BlockPos pos, double ratio) {
        if (!(level.getBlockEntity(pos) instanceof ElectricBurnerBlockEntity burner)) {
            return;
        }
        boolean upgraded = burner.getUpgradedFromBlock();
        double maxHeat = upgraded ? ElectricBurnerBlockEntity.UPGRADED_MAX_HEAT
            : ElectricBurnerBlockEntity.MAX_HEAT;
        burner.heat = maxHeat * ratio;
        burner.energy.extractEnergy(burner.energy.getEnergyStored(), false);
        int maxEnergy = burner.energy.getMaxEnergyStored();
        burner.energy.receiveEnergy((int) Math.round(maxEnergy * ratio), false);
        burner.setChanged();
    }

    private MoreBurnersTestSupport() {
    }
}
