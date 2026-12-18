package net.claustra01.poweredtfc.gametest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import com.simibubi.create.content.kinetics.belt.BeltSlope;
import com.simibubi.create.content.kinetics.belt.transport.BeltInventory;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class FanTestSupport {
    public static EncasedFanBlockEntity placeFan(Level level, BlockPos fanPos, Direction facing, int speed) {
        BlockPos motorPos = fanPos.relative(facing.getOpposite());
        level.setBlockAndUpdate(motorPos, AllBlocks.CREATIVE_MOTOR.getDefaultState()
            .setValue(BlockStateProperties.FACING, facing));
        CreativeMotorBlockEntity motor = (CreativeMotorBlockEntity) level.getBlockEntity(motorPos);
        if (motor != null) {
            motor.generatedSpeed.setValue(speed);
        }
        level.setBlockAndUpdate(fanPos, AllBlocks.ENCASED_FAN.getDefaultState()
            .setValue(BlockStateProperties.FACING, facing));
        return level.getBlockEntity(fanPos) instanceof EncasedFanBlockEntity fan ? fan : null;
    }

    public static void placeFire(Level level, BlockPos pos) {
        level.setBlockAndUpdate(pos.below(), Blocks.NETHERRACK.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.FIRE.defaultBlockState());
    }

    public static void placeLava(Level level, BlockPos pos) {
        level.setBlockAndUpdate(pos, Blocks.LAVA.defaultBlockState());
    }

    public static void placeWater(Level level, BlockPos pos) {
        level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
    }

    public static boolean placeDepotItem(Level level, BlockPos pos, ItemStack stack) {
        level.setBlockAndUpdate(pos, AllBlocks.DEPOT.getDefaultState());
        if (!(level.getBlockEntity(pos) instanceof DepotBlockEntity depot)) {
            return false;
        }
        depot.setHeldItem(stack.copy());
        depot.setChanged();
        depot.notifyUpdate();
        return true;
    }

    public static void setDepotItem(Level level, BlockPos pos, ItemStack stack) {
        if (level.getBlockEntity(pos) instanceof DepotBlockEntity depot) {
            depot.setHeldItem(stack.copy());
            depot.setChanged();
            depot.notifyUpdate();
        }
    }

    public static ItemStack depotItem(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof DepotBlockEntity depot) {
            return depot.getHeldItem().copy();
        }
        return ItemStack.EMPTY;
    }

    public static boolean placeBelt(Level level, BlockPos startPos) {
        BlockState start = AllBlocks.BELT.getDefaultState()
            .setValue(BeltBlock.SLOPE, BeltSlope.HORIZONTAL)
            .setValue(BeltBlock.PART, BeltPart.START)
            .setValue(HorizontalKineticBlock.HORIZONTAL_FACING, Direction.EAST)
            .setValue(BlockStateProperties.WATERLOGGED, false);
        level.setBlockAndUpdate(startPos, start);
        level.setBlockAndUpdate(startPos.east(), start.setValue(BeltBlock.PART, BeltPart.END));
        BeltBlock.initBelt(level, startPos);
        return level.getBlockEntity(startPos) instanceof BeltBlockEntity belt && belt.isController();
    }

    public static boolean placeBeltItem(Level level, BlockPos startPos, ItemStack stack) {
        if (!placeBelt(level, startPos)) {
            return false;
        }
        setBeltItem(level, startPos, stack);
        return true;
    }

    public static ItemStack beltItem(Level level, BlockPos startPos) {
        if (!(level.getBlockEntity(startPos) instanceof BeltBlockEntity belt)) {
            return ItemStack.EMPTY;
        }
        BeltBlockEntity controller = belt.getControllerBE();
        if (controller == null) {
            return ItemStack.EMPTY;
        }
        BeltInventory inventory = controller.getInventory();
        if (inventory == null) {
            return ItemStack.EMPTY;
        }
        for (TransportedItemStack item : inventory.getTransportedItems()) {
            if (!item.stack.isEmpty()) {
                return item.stack.copy();
            }
        }
        return ItemStack.EMPTY;
    }

    public static void setBeltItem(Level level, BlockPos startPos, ItemStack stack) {
        if (!(level.getBlockEntity(startPos) instanceof BeltBlockEntity belt)) {
            return;
        }
        BeltBlockEntity controller = belt.getControllerBE();
        if (controller == null) {
            return;
        }
        BeltInventory inventory = controller.getInventory();
        if (inventory == null) {
            return;
        }
        for (TransportedItemStack item : inventory.getTransportedItems()) {
            item.stack = stack.copy();
            controller.setChanged();
            controller.notifyUpdate();
            return;
        }
        TransportedItemStack item = new TransportedItemStack(stack.copy());
        item.beltPosition = 0.5f;
        inventory.addItem(item);
        controller.setChanged();
        controller.notifyUpdate();
    }

    private FanTestSupport() {
    }
}
