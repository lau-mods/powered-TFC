package net.claustra01.poweredtfc.mixin;

import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour.TransportedResult;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessing;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import net.claustra01.poweredtfc.fan.FanTfcHeating;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FanProcessing.class)
public abstract class FanProcessingMixin {
    @Inject(method = "canProcess(Lnet/minecraft/world/entity/item/ItemEntity;"
        + "Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;)Z",
        at = @At("HEAD"), cancellable = true)
    private static void poweredtfc$canProcessTfcHeat(ItemEntity entity, FanProcessingType type,
        CallbackInfoReturnable<Boolean> callback) {
        if (suppressesCreate(entity, entity.level(), type)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "applyProcessing(Lnet/minecraft/world/entity/item/ItemEntity;"
        + "Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;)Z",
        at = @At("HEAD"), cancellable = true)
    private static void poweredtfc$applyTfcHeat(ItemEntity entity, FanProcessingType type,
        CallbackInfoReturnable<Boolean> callback) {
        if (suppressesCreate(entity, entity.level(), type)) {
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "applyProcessing(Lcom/simibubi/create/content/kinetics/belt/transport/TransportedItemStack;"
        + "Lnet/minecraft/world/level/Level;"
        + "Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;)"
        + "Lcom/simibubi/create/content/kinetics/belt/behaviour/TransportedItemStackHandlerBehaviour$TransportedResult;",
        at = @At("HEAD"), cancellable = true)
    private static void poweredtfc$applyTfcHeat(TransportedItemStack stack, Level level, FanProcessingType type,
        CallbackInfoReturnable<TransportedResult> callback) {
        if (suppressesCreate(stack, level, type)) {
            callback.setReturnValue(TransportedResult.doNothing());
        }
    }

    private static boolean suppressesCreate(Object key, Level level, FanProcessingType type) {
        return (type == AllFanProcessingTypes.SMOKING || type == AllFanProcessingTypes.BLASTING)
            && FanTfcHeating.isProtectedFromCreate(key, level);
    }
}
