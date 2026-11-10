package net.claustra01.poweredtfc.kinetics;

import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.SimpleKineticBlockEntity;
import net.dries007.tfc.common.blockentities.rotation.GearBoxBlockEntity;
import net.dries007.tfc.util.rotation.Node;
import net.dries007.tfc.util.rotation.Rotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Lets a simple Create relay act as a generator while a TFC gear box outputs toward its shaft.
 * The generator transitions mirror {@code GeneratingKineticBlockEntity#applyNewSpeed}.
 */
public final class TfcGearboxInput {
    /** Shafts, cogwheels and encased shafts/cogwheels: Create relays without their own generation or split shafts. */
    public static boolean accepts(KineticBlockEntity relay) {
        return relay.getClass() == KineticBlockEntity.class || relay instanceof SimpleKineticBlockEntity;
    }

    /** True while TFC rotation is what drives this relay's Create network, not an overpowering Create source. */
    public static boolean isDriving(KineticBlockEntity relay) {
        return accepts(relay) && relay.isSource() && !relay.hasSource();
    }

    public static float readRpm(KineticBlockEntity relay) {
        Level level = relay.getLevel();
        BlockPos pos = relay.getBlockPos();
        BlockState state = relay.getBlockState();
        if (!(state.getBlock() instanceof IRotate rotate)) {
            return 0;
        }
        for (Direction toGearbox : Direction.values()) {
            BlockPos gearboxPos = pos.relative(toGearbox);
            if (!rotate.hasShaftTowards(level, pos, state, toGearbox) || !level.isLoaded(gearboxPos)
                || !(level.getBlockEntity(gearboxPos) instanceof GearBoxBlockEntity gearbox)) {
                continue;
            }
            Direction exit = toGearbox.getOpposite();
            Node node = gearbox.getRotationNode();
            Rotation rotation = node.connections().contains(exit) ? node.rotation(exit) : null;
            if (rotation != null && rotation.speed() != 0) {
                return -MechanicalPowerConversion.radiansPerTickToRpm(rotation.speed())
                    * rotation.direction().getAxisDirection().getStep();
            }
        }
        return 0;
    }

    /** Restart generation after another generator that overpowered this relay has gone away. */
    public static boolean needsRestart(KineticBlockEntity relay, float rpm) {
        return rpm != 0 && !relay.hasSource() && relay.getTheoreticalSpeed() != rpm;
    }

    public static void applyRpm(KineticBlockEntity relay, float rpm) {
        float previous = relay.getTheoreticalSpeed();
        if (previous != rpm) {
            if (rpm == 0) {
                if (relay.hasSource()) {
                    relay.getOrCreateNetwork().updateCapacityFor(relay, 0);
                } else {
                    relay.detachKinetics();
                    relay.setSpeed(0);
                    relay.setNetwork(null);
                }
            } else if (previous == 0) {
                startNetwork(relay, rpm);
            } else if (!relay.hasSource()) {
                relay.detachKinetics();
                relay.setSpeed(rpm);
                relay.attachKinetics();
            } else if (Math.abs(previous) < Math.abs(rpm)) {
                relay.detachKinetics();
                relay.source = null;
                startNetwork(relay, rpm);
            } else if (Math.signum(previous) != Math.signum(rpm)) {
                relay.getLevel().destroyBlock(relay.getBlockPos(), true);
                return;
            }
        }
        if (relay.hasNetwork() && rpm != 0) {
            KineticNetwork network = relay.getOrCreateNetwork();
            network.updateCapacityFor(relay, relay.calculateAddedStressCapacity());
            network.updateStressFor(relay, relay.calculateStressApplied());
            network.updateStress();
        }
        relay.onSpeedChanged(previous);
        relay.sendData();
    }

    private static void startNetwork(KineticBlockEntity relay, float rpm) {
        relay.setSpeed(rpm);
        relay.setNetwork(relay.getBlockPos().asLong());
        relay.attachKinetics();
    }

    private TfcGearboxInput() {
    }
}
