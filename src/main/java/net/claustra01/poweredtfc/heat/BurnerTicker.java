package net.claustra01.poweredtfc.heat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.TickingBlockEntity;

public final class BurnerTicker implements TickingBlockEntity {
    private final TickingBlockEntity delegate;
    private final Runnable supplyHeat;

    public BurnerTicker(TickingBlockEntity delegate, Runnable supplyHeat) {
        this.delegate = delegate;
        this.supplyHeat = supplyHeat;
    }

    @Override
    public void tick() {
        delegate.tick();
        supplyHeat.run();
    }

    @Override
    public boolean isRemoved() {
        return delegate.isRemoved();
    }

    @Override
    public BlockPos getPos() {
        return delegate.getPos();
    }

    @Override
    public String getType() {
        return delegate.getType();
    }
}
