package net.claustra01.poweredtfc.mixin;

import com.simibubi.create.content.kinetics.base.DirectionalShaftHalvesBlockEntity;
import com.simibubi.create.content.kinetics.gearbox.GearboxBlockEntity;
import net.claustra01.poweredtfc.config.PoweredTFCConfig;
import net.claustra01.poweredtfc.kinetics.CreateGearboxOutput;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(GearboxBlockEntity.class)
public abstract class GearboxBlockEntityMixin extends DirectionalShaftHalvesBlockEntity {
    @Unique
    private final CreateGearboxOutput poweredtfc$tfcOutput = new CreateGearboxOutput(this);

    private GearboxBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void tick() {
        super.tick();
        poweredtfc$tfcOutput.tick();
        float previousImpact = lastStressApplied;
        float impact = calculateStressApplied();
        if (impact != previousImpact && !level.isClientSide && hasNetwork()) {
            getOrCreateNetwork().updateStressFor(this, impact);
            getOrCreateNetwork().updateStress();
            sendData();
        }
    }

    @Override
    public float calculateStressApplied() {
        if (!poweredtfc$tfcOutput.isActive()) {
            return super.calculateStressApplied();
        }
        lastStressApplied = PoweredTFCConfig.CREATE_TO_TFC_STRESS_IMPACT.get();
        return lastStressApplied;
    }

    @Override
    public void remove() {
        poweredtfc$tfcOutput.remove();
        super.remove();
    }

    @Override
    public void onChunkUnloaded() {
        poweredtfc$tfcOutput.remove();
        super.onChunkUnloaded();
    }
}
