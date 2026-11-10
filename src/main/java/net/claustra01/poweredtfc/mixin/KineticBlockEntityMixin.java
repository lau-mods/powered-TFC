package net.claustra01.poweredtfc.mixin;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.claustra01.poweredtfc.config.PoweredTFCConfig;
import net.claustra01.poweredtfc.kinetics.TfcGearboxInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KineticBlockEntity.class)
public abstract class KineticBlockEntityMixin {
    @Shadow
    protected float lastCapacityProvided;
    @Unique
    private float poweredtfc$tfcRpm;

    @Inject(method = "tick", at = @At("HEAD"))
    private void poweredtfc$readTfcGearbox(CallbackInfo callback) {
        KineticBlockEntity self = (KineticBlockEntity) (Object) this;
        if (!TfcGearboxInput.accepts(self) || self.getLevel() == null || self.getLevel().isClientSide) {
            return;
        }
        float rpm = TfcGearboxInput.readRpm(self);
        if (rpm != poweredtfc$tfcRpm || TfcGearboxInput.needsRestart(self, rpm)) {
            poweredtfc$tfcRpm = rpm;
            TfcGearboxInput.applyRpm(self, rpm);
        }
    }

    @Inject(method = "getGeneratedSpeed", at = @At("HEAD"), cancellable = true)
    private void poweredtfc$tfcGeneratedSpeed(CallbackInfoReturnable<Float> callback) {
        if (poweredtfc$tfcRpm != 0) {
            callback.setReturnValue(poweredtfc$tfcRpm);
        }
    }

    @Inject(method = "calculateAddedStressCapacity", at = @At("HEAD"), cancellable = true)
    private void poweredtfc$tfcStressCapacity(CallbackInfoReturnable<Float> callback) {
        if (poweredtfc$tfcRpm != 0) {
            lastCapacityProvided = PoweredTFCConfig.TFC_TO_CREATE_STRESS_CAPACITY.get();
            callback.setReturnValue(lastCapacityProvided);
        }
    }
}
