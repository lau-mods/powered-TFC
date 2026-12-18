package net.claustra01.poweredtfc.mixin;

import net.claustra01.poweredtfc.compat.createlowheated.BasicBurnerHeat;
import net.claustra01.poweredtfc.compat.createlowheated.BasicBurnerSupply;
import net.claustra01.poweredtfc.heat.BurnerTicker;
import net.claustra01.poweredtfc.heat.OptionalBurnerHeat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Level.class)
public abstract class LevelBurnerTickerMixin {
    @ModifyVariable(method = "addBlockEntityTicker", at = @At("HEAD"), argsOnly = true)
    private TickingBlockEntity poweredtfc$wrapBasicBurnerTicker(TickingBlockEntity ticker) {
        Level level = (Level) (Object) this;
        if (!level.isClientSide()
            && OptionalBurnerHeat.isBlock(level, ticker.getPos(), BasicBurnerHeat.BLOCK_ID)) {
            return new BurnerTicker(ticker, () -> BasicBurnerSupply.supplyHeat(level, ticker.getPos()));
        }
        return ticker;
    }
}
