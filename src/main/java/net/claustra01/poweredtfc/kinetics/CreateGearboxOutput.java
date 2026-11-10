package net.claustra01.poweredtfc.kinetics;

import com.simibubi.create.content.kinetics.base.DirectionalShaftHalvesBlockEntity;
import java.util.EnumSet;
import net.dries007.tfc.util.rotation.Node;
import net.dries007.tfc.util.rotation.RotationNetworkManager;
import net.dries007.tfc.util.rotation.SourceNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

/**
 * Registers a turning Create gearbox as a TFC rotation source while a TFC rotation node faces one of its shafts.
 * The TFC rotation follows the Create speed of the first connected face.
 */
public final class CreateGearboxOutput {
    private final DirectionalShaftHalvesBlockEntity gearbox;
    @Nullable
    private SourceNode node;
    @Nullable
    private Direction face;

    public CreateGearboxOutput(DirectionalShaftHalvesBlockEntity gearbox) {
        this.gearbox = gearbox;
    }

    public boolean isActive() {
        return node != null;
    }

    public void tick() {
        Level level = gearbox.getLevel();
        RotationNetworkManager manager = RotationNetworkManager.get(level);
        Direction output = gearbox.getTheoreticalSpeed() == 0 ? null : findTfcFace(manager);
        if (node != null && output != face) {
            remove();
        }
        if (output == null) {
            return;
        }
        if (node == null) {
            BlockPos pos = gearbox.getBlockPos();
            SourceNode candidate = new SourceNode(pos, shaftFaces(), output.getOpposite(), 0) {
                @Override
                public String toString() {
                    return "Create gearbox TFC output at " + pos();
                }
            };
            if (!manager.addSource(candidate)) {
                return;
            }
            node = candidate;
            face = output;
        }
        boolean looped = !level.isClientSide && gearbox.hasNetwork()
            && gearbox.getOrCreateNetwork().sources.keySet().stream().anyMatch(TfcGearboxInput::isDriving);
        float faceRpm = looped ? 0 : gearbox.getSpeed() * axisModifier(output);
        node.rotation().tick();
        node.rotation().setSpeed(MechanicalPowerConversion.rpmToRadiansPerTick(faceRpm)
            * output.getAxisDirection().getStep());
    }

    public void remove() {
        if (node != null && gearbox.getLevel() != null) {
            RotationNetworkManager.get(gearbox.getLevel()).remove(node);
        }
        node = null;
        face = null;
    }

    @Nullable
    private Direction findTfcFace(RotationNetworkManager manager) {
        for (Direction direction : shaftFaces()) {
            Node adjacent = manager.getNode(gearbox.getBlockPos().relative(direction));
            if (adjacent != null && adjacent.connections().contains(direction.getOpposite())) {
                return direction;
            }
        }
        return null;
    }

    private EnumSet<Direction> shaftFaces() {
        Direction.Axis axis = gearbox.getBlockState().getValue(BlockStateProperties.AXIS);
        EnumSet<Direction> faces = EnumSet.allOf(Direction.class);
        faces.removeIf(direction -> direction.getAxis() == axis);
        return faces;
    }

    /** Same face modifier that Create's RotationPropagator applies to gearbox shafts. */
    private float axisModifier(Direction direction) {
        if (!gearbox.hasSource()) {
            return 1;
        }
        Direction source = gearbox.getSourceFacing();
        if (direction.getAxis() == source.getAxis()) {
            return direction == source ? 1 : -1;
        }
        return direction.getAxisDirection() == source.getAxisDirection() ? -1 : 1;
    }
}
