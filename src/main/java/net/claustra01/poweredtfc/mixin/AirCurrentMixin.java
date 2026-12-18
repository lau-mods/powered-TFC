package net.claustra01.poweredtfc.mixin;

import java.util.List;

import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.fan.AirCurrent;
import com.simibubi.create.content.kinetics.fan.IAirCurrentSource;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import net.claustra01.poweredtfc.fan.FanTfcHeating;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AirCurrent.class)
public abstract class AirCurrentMixin {
    @Shadow
    public IAirCurrentSource source;

    @Shadow
    public Direction direction;

    @Shadow
    public boolean pushing;

    @Shadow
    public float maxDistance;

    @Shadow
    public AABB bounds;

    @Shadow
    protected List<Entity> caughtEntities;

    @Shadow
    protected List<Pair<TransportedItemStackHandlerBehaviour, FanProcessingType>> affectedItemHandlers;

    @Inject(method = "tick()V", at = @At("HEAD"))
    private void poweredtfc$tickTfcFan(CallbackInfo callback) {
        Level level = source.getAirCurrentWorld();
        if (level == null || level.isClientSide()) {
            return;
        }
        FanTfcHeating.tickAirCurrent(level, source, direction, pushing, maxDistance, bounds, caughtEntities,
            affectedItemHandlers);
    }
}
