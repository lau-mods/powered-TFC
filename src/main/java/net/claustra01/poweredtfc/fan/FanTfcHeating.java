package net.claustra01.poweredtfc.fan;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour.TransportedResult;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.fan.AirCurrent;
import com.simibubi.create.content.kinetics.fan.IAirCurrentSource;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import net.claustra01.poweredtfc.config.PoweredTFCConfig;
import net.createmod.catnip.math.VecHelper;
import net.dries007.tfc.common.component.TFCComponents;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.component.heat.HeatComponent;
import net.dries007.tfc.common.component.heat.HeatDefinition;
import net.dries007.tfc.common.component.heat.IHeat;
import net.dries007.tfc.common.recipes.HeatingRecipe;
import net.dries007.tfc.config.TFCConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import org.apache.commons.lang3.tuple.Pair;

public final class FanTfcHeating {
    private enum Medium {
        NONE,
        FIRE,
        LAVA,
        WATER
    }

    private record Segment(float startOffset, float endOffset, Medium medium) {
    }

    private static final class MediumPath {
        private final boolean pushing;
        private final float maxDistance;
        private final List<Segment> segments;
        private final boolean hasMedium;

        private MediumPath(boolean pushing, float maxDistance, List<Segment> segments, boolean hasMedium) {
            this.pushing = pushing;
            this.maxDistance = maxDistance;
            this.segments = segments;
            this.hasMedium = hasMedium;
        }

        private Medium mediumAt(float distance) {
            if (distance < 0.0f || distance > maxDistance) {
                return Medium.NONE;
            }
            for (Segment segment : segments) {
                if (pushing ? distance <= segment.endOffset() : distance >= segment.endOffset()) {
                    return segment.medium();
                }
            }
            return Medium.NONE;
        }
    }

    private static final class Processed {
        private final ItemStack stack;
        private final List<ItemStack> outputs;
        private final boolean changed;
        private final boolean protectFromCreate;

        private Processed(ItemStack stack, List<ItemStack> outputs, boolean changed, boolean protectFromCreate) {
            this.stack = stack;
            this.outputs = outputs;
            this.changed = changed;
            this.protectFromCreate = protectFromCreate;
        }
    }

    private static final Map<Object, Long> PROTECTED_FROM_CREATE = new WeakHashMap<>();

    public static boolean isProtectedFromCreate(Object key, Level level) {
        if (key == null || level == null) {
            return false;
        }
        synchronized (PROTECTED_FROM_CREATE) {
            Long protectedAt = PROTECTED_FROM_CREATE.get(key);
            return protectedAt != null && protectedAt == level.getGameTime();
        }
    }

    private static void protectFromCreate(Object key, Level level) {
        synchronized (PROTECTED_FROM_CREATE) {
            PROTECTED_FROM_CREATE.put(key, level.getGameTime());
        }
    }

    public static void tickAirCurrent(Level level, IAirCurrentSource source, Direction direction, boolean pushing,
        float maxDistance, AABB bounds, List<Entity> caughtEntities,
        List<Pair<TransportedItemStackHandlerBehaviour, FanProcessingType>> affectedItemHandlers) {
        if (level == null || level.isClientSide() || source == null || direction == null) {
            return;
        }
        BlockPos sourcePos = source.getAirCurrentPos();
        if (sourcePos == null) {
            return;
        }
        MediumPath path = buildPath(level, sourcePos, direction, pushing, maxDistance);
        if (!path.hasMedium) {
            return;
        }
        if (caughtEntities != null && bounds != null) {
            for (Entity entity : caughtEntities) {
                if (!(entity instanceof ItemEntity item)) {
                    continue;
                }
                if (!entity.isAlive() || !entity.getBoundingBox().intersects(bounds)
                    || AirCurrent.isPlayerCreativeFlying(entity)) {
                    continue;
                }
                double distance = VecHelper.alignedDistanceToFace(entity.position(), sourcePos, direction);
                Medium medium = path.mediumAt((float) distance);
                if (medium == Medium.NONE) {
                    continue;
                }
                processItemEntity(level, item, medium);
            }
        }
        if (affectedItemHandlers != null) {
            for (Pair<TransportedItemStackHandlerBehaviour, FanProcessingType> pair : affectedItemHandlers) {
                TransportedItemStackHandlerBehaviour behaviour = pair.getLeft();
                if (behaviour == null) {
                    continue;
                }
                Level world = behaviour.getWorld();
                if (world == null || world.isClientSide()) {
                    continue;
                }
                Medium medium = mediumForHandler(level, path, behaviour, sourcePos, direction);
                if (medium == Medium.NONE) {
                    continue;
                }
                behaviour.handleProcessingOnAllItems(item -> processTransported(level, behaviour, item, medium));
            }
        }
    }

    private static MediumPath buildPath(Level level, BlockPos sourcePos, Direction direction, boolean pushing,
        float maxDistance) {
        if (maxDistance <= 0.0f) {
            return new MediumPath(pushing, maxDistance, List.of(), false);
        }
        int limit = (int) maxDistance;
        if (limit < maxDistance) {
            limit++;
        }
        if (limit <= 0) {
            return new MediumPath(pushing, maxDistance, List.of(), false);
        }
        int start = pushing ? 1 : limit;
        int end = pushing ? limit : 1;
        int step = pushing ? 1 : -1;
        List<Segment> segments = new ArrayList<>();
        Medium lastMedium = Medium.NONE;
        Segment current = null;
        for (int offset = start; pushing ? offset <= end : offset >= end; offset += step) {
            BlockPos pos = sourcePos.relative(direction, offset);
            Medium atOffset = classify(level.getBlockState(pos));
            // Another Create catalyst starts a new segment even when it has no TFC effect.
            if (atOffset != Medium.NONE || (lastMedium != Medium.NONE && FanProcessingType.getAt(level, pos) != null)) {
                lastMedium = atOffset;
            }
            if (current == null) {
                current = new Segment(offset + (pushing ? -1 : 0), 0.0f, lastMedium);
            } else if (current.medium() != lastMedium) {
                segments.add(new Segment(current.startOffset(), offset + (pushing ? -1 : 0), current.medium()));
                current = new Segment(offset + (pushing ? -1 : 0), 0.0f, lastMedium);
            }
        }
        if (current != null) {
            segments.add(new Segment(current.startOffset(), pushing ? limit : 0.0f, current.medium()));
        }
        boolean hasMedium = false;
        for (Segment segment : segments) {
            if (segment.medium() != Medium.NONE) {
                hasMedium = true;
                break;
            }
        }
        return new MediumPath(pushing, maxDistance, segments, hasMedium);
    }

    private static Medium mediumForHandler(Level level, MediumPath path,
        TransportedItemStackHandlerBehaviour behaviour, BlockPos sourcePos, Direction direction) {
        BlockPos pos = behaviour.getPos();
        Medium direct = classify(level.getBlockState(pos));
        if (direct != Medium.NONE || FanProcessingType.getAt(level, pos) != null) {
            return direct;
        }
        int offset = (pos.getX() - sourcePos.getX()) * direction.getStepX()
            + (pos.getY() - sourcePos.getY()) * direction.getStepY()
            + (pos.getZ() - sourcePos.getZ()) * direction.getStepZ();
        if (offset < 1) {
            return Medium.NONE;
        }
        return path.mediumAt(offset - 1.0f);
    }

    private static Medium classify(BlockState state) {
        if (state.is(Blocks.FIRE)) {
            return Medium.FIRE;
        }
        if (Fluids.LAVA.isSame(state.getFluidState().getType())) {
            return Medium.LAVA;
        }
        if (Fluids.WATER.isSame(state.getFluidState().getType())) {
            return Medium.WATER;
        }
        return Medium.NONE;
    }

    private static void processItemEntity(Level level, ItemEntity entity, Medium medium) {
        Processed processed = processStack(level, entity.getItem(), medium);
        if (processed == null) {
            return;
        }
        if (processed.protectFromCreate) {
            protectFromCreate(entity, level);
        }
        if (processed.outputs != null) {
            entity.setItem(processed.outputs.get(0).copy());
            for (int index = 1; index < processed.outputs.size(); index++) {
                ItemEntity extra = new ItemEntity(level, entity.getX(), entity.getY(), entity.getZ(),
                    processed.outputs.get(index).copy());
                extra.setDeltaMovement(entity.getDeltaMovement());
                level.addFreshEntity(extra);
            }
        } else if (processed.changed) {
            entity.setItem(processed.stack);
        }
    }

    private static TransportedResult processTransported(Level level, TransportedItemStackHandlerBehaviour behaviour,
        TransportedItemStack item, Medium medium) {
        Processed processed = processStack(level, item.stack, medium);
        if (processed == null) {
            return TransportedResult.doNothing();
        }
        if (processed.protectFromCreate) {
            protectFromCreate(item, level);
        }
        if (processed.outputs != null) {
            List<TransportedItemStack> outputs = new ArrayList<>();
            for (ItemStack output : processed.outputs) {
                TransportedItemStack similar = item.getSimilar();
                similar.stack = output.copy();
                if (processed.protectFromCreate) {
                    protectFromCreate(similar, level);
                }
                outputs.add(similar);
            }
            return TransportedResult.convertTo(outputs);
        }
        if (processed.changed) {
            item.stack = processed.stack;
            var owner = behaviour.blockEntity instanceof BeltBlockEntity belt
                ? belt.getControllerBE() : behaviour.blockEntity;
            if (owner != null) {
                owner.notifyUpdate();
            }
        }
        return TransportedResult.doNothing();
    }

    private static Processed processStack(Level level, ItemStack original, Medium medium) {
        if (original.isEmpty()) {
            return null;
        }
        return switch (medium) {
            case FIRE -> {
                int cap = PoweredTFCConfig.FIRE_HEAT.get();
                yield cap <= 0 ? null : heat(original, cap);
            }
            case LAVA -> {
                int cap = PoweredTFCConfig.LAVA_HEAT.get();
                yield cap <= 0 ? null : heat(original, cap);
            }
            case WATER -> {
                double rate = PoweredTFCConfig.WATER_COOLING_RATE.get();
                yield rate <= 0.0 ? null : cool(original, rate);
            }
            default -> null;
        };
    }

    private static Processed heat(ItemStack original, int cap) {
        ItemStack stack = original.copy();
        IHeat heat = getOrCreateHeat(stack);
        if (heat == null) {
            return null;
        }
        float before = heat.getTemperature();
        HeatCapability.addTemp(heat, cap);
        float after = heat.getTemperature();
        HeatingRecipe recipe = HeatingRecipe.getRecipe(stack);
        if (recipe != null && recipe.matches(stack) && recipe.isValidTemperature(after)) {
            FluidStack fluid = recipe.assembleFluid(stack);
            if (fluid == null || fluid.isEmpty()) {
                ItemStack single = recipe.assembleItem(stack.copyWithCount(1));
                if (!single.isEmpty()) {
                    List<ItemStack> outputs = scaleOutputs(single, stack.getCount());
                    if (outputs != null) {
                        return new Processed(null, outputs, true, true);
                    }
                }
            }
        }
        boolean changed = after != before || HeatCapability.has(stack) != HeatCapability.has(original);
        return new Processed(changed ? stack : null, null, changed, true);
    }

    private static Processed cool(ItemStack original, double rate) {
        ItemStack stack = original.copy();
        IHeat heat = getOrCreateHeat(stack);
        if (heat == null) {
            return null;
        }
        float current = heat.getTemperature();
        double scaledRate = rate * TFCConfig.SERVER.deviceHeatingModifier.get();
        float updated = Math.max(0.0f, current - (float) scaledRate);
        boolean changed = updated != current || HeatCapability.has(stack) != HeatCapability.has(original);
        if (changed) {
            heat.setTemperature(updated);
        }
        return new Processed(changed ? stack : null, null, changed, false);
    }

    private static IHeat getOrCreateHeat(ItemStack stack) {
        IHeat heat = HeatCapability.get(stack);
        if (heat != null) {
            return heat;
        }
        HeatDefinition definition = HeatCapability.getDefinition(stack);
        if (definition == null) {
            return null;
        }
        stack.set(TFCComponents.HEAT, HeatComponent.of(definition));
        return HeatCapability.get(stack);
    }

    private static List<ItemStack> scaleOutputs(ItemStack single, int inputCount) {
        long total = (long) single.getCount() * inputCount;
        if (total <= 0 || total > Integer.MAX_VALUE) {
            return null;
        }
        int maxStackSize = Math.max(1, single.getMaxStackSize());
        List<ItemStack> outputs = new ArrayList<>();
        long remaining = total;
        while (remaining > 0) {
            int count = (int) Math.min(remaining, maxStackSize);
            outputs.add(single.copyWithCount(count));
            remaining -= count;
        }
        return Collections.unmodifiableList(outputs);
    }

    private FanTfcHeating() {
    }
}
