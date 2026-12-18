package net.claustra01.poweredtfc.compat.moreburners;

import net.claustra01.poweredtfc.config.PoweredTFCConfig;
import net.minecraft.resources.ResourceLocation;

public final class ElectricBurnerHeat {
    public static final ResourceLocation BLOCK_ID =
        ResourceLocation.fromNamespaceAndPath("moreburners", "electric_burner");

    public static float computeTemperature(double storedHeat, double maxHeat, boolean upgraded,
        int redstoneSignal) {
        if (maxHeat <= 0) {
            return 0;
        }
        double chargeRatio = storedHeat / maxHeat;
        double outputCap = redstoneSignal <= 0 ? 1.0 : redstoneSignal / 16.0;
        float upperLimit = upgraded ? PoweredTFCConfig.SEETHING_HEAT.get()
            : PoweredTFCConfig.KINDLED_HEAT.get();
        if (upperLimit <= 0) {
            return 0;
        }
        return (float) (upperLimit * Math.min(chargeRatio, outputCap));
    }

    private ElectricBurnerHeat() {
    }
}
