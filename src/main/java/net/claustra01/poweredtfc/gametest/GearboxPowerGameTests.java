package net.claustra01.poweredtfc.gametest;

import java.util.List;

import javax.xml.parsers.ParserConfigurationException;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import net.claustra01.poweredtfc.PoweredTFC;
import net.claustra01.poweredtfc.air.EncasedFanAir;
import net.claustra01.poweredtfc.config.PoweredTFCConfig;
import net.claustra01.poweredtfc.heat.BlazeBurnerHeat;
import net.claustra01.poweredtfc.kinetics.MechanicalPowerConversion;
import net.dries007.tfc.common.blockentities.CharcoalForgeBlockEntity;
import net.dries007.tfc.common.blockentities.rotation.CreativeRotationBlockEntity;
import net.dries007.tfc.common.blockentities.rotation.RotatingBlockEntity;
import net.dries007.tfc.common.blocks.DirectionPropertyBlock;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.rotation.CreativeRotationBlock;
import net.dries007.tfc.common.capabilities.BlockCapabilities;
import net.dries007.tfc.util.rotation.Rotation;
import net.dries007.tfc.util.rotation.RotationNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

@GameTestHolder(PoweredTFC.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GearboxPowerGameTests {
    private static final float EPSILON = 0.0001f;

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 40)
    public static void createGearboxDrivesTfcDevices(GameTestHelper helper) {
        BlockPos motorPos = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos gearboxPos = motorPos.east();
        BlockPos axlePos = gearboxPos.east();
        BlockPos conflictingSourcePos = axlePos.east();
        BlockPos verticalGearboxPos = helper.absolutePos(new BlockPos(2, 2, 3));
        BlockPos verticalAxlePos = verticalGearboxPos.above();
        placeCreateMotor(helper, motorPos, Direction.EAST, 120);
        placeCreateGearbox(helper, gearboxPos, Direction.Axis.Y);
        placeTfcAxle(helper, axlePos, Direction.Axis.X);
        placeCreateMotor(helper, verticalGearboxPos.west(), Direction.EAST, 120);
        placeCreateGearbox(helper, verticalGearboxPos, Direction.Axis.Z);
        placeTfcAxle(helper, verticalAxlePos, Direction.Axis.Y);

        helper.runAfterDelay(8, () -> {
            Rotation axleRotation = tfcRotation(helper, axlePos);
            helper.assertTrue(axleRotation != null && Math.abs(Math.abs(axleRotation.speed()) - (float) Math.PI / 5)
                    < EPSILON && axleRotation.positiveDirection() == Direction.EAST,
                "A 120 RPM gearbox must turn the TFC axle at pi/5 radians per tick in its Create face direction");
            Rotation verticalRotation = tfcRotation(helper, verticalAxlePos);
            helper.assertTrue(verticalRotation != null
                    && Math.abs(Math.abs(verticalRotation.speed()) - (float) Math.PI / 5) < EPSILON,
                "A vertical gearbox must also drive a TFC axle on its upper face");
            KineticBlockEntity gearbox = blockEntity(helper, gearboxPos, KineticBlockEntity.class);
            helper.assertTrue(Float.valueOf(32).equals(gearbox.getOrCreateNetwork().members.get(gearbox)),
                "A gearbox driving TFC must apply 32 SU per RPM to its Create network");
            setCreateMotorSpeed(helper, motorPos, -120);
        });
        helper.runAfterDelay(11, () -> {
            Rotation axleRotation = tfcRotation(helper, axlePos);
            helper.assertTrue(axleRotation != null && axleRotation.positiveDirection() == Direction.WEST,
                "Reversing the Create input must reverse the delivered TFC axle rotation");
            helper.getLevel().setBlockAndUpdate(conflictingSourcePos,
                TFCBlocks.CREATIVE_MOTOR.get().defaultBlockState()
                    .setValue(CreativeRotationBlock.AXIS, Direction.Axis.X));
        });
        helper.runAfterDelay(17, () -> {
            helper.assertTrue(helper.getLevel().getBlockState(conflictingSourcePos).isAir(),
                "TFC must reject and remove a second source connected to the gearbox network");
            helper.getLevel().removeBlock(axlePos, false);
        });
        helper.runAfterDelay(20, () -> {
            KineticBlockEntity gearbox = blockEntity(helper, gearboxPos, KineticBlockEntity.class);
            helper.assertTrue(RotationNetworkManager.get(helper.getLevel()).getNode(gearboxPos) == null
                    && Float.valueOf(0).equals(gearbox.getOrCreateNetwork().members.get(gearbox)),
                "A gearbox without TFC devices must leave the TFC network and apply no extra stress");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 40)
    public static void tfcGearboxDrivesCreateDevices(GameTestHelper helper) {
        BlockPos sourcePos = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos gearboxPos = sourcePos.east();
        BlockPos shaftPos = gearboxPos.east();
        BlockPos sideShaftPos = gearboxPos.south();
        placeTfcMotor(helper, sourcePos, Direction.Axis.X, 32);
        placeTfcGearbox(helper, gearboxPos, Direction.WEST, Direction.EAST, Direction.SOUTH);
        placeCreateShaft(helper, shaftPos, Direction.Axis.X);
        placeCreateShaft(helper, sideShaftPos, Direction.Axis.Z);

        helper.runAfterDelay(8, () -> {
            KineticBlockEntity shaft = blockEntity(helper, shaftPos, KineticBlockEntity.class);
            helper.assertTrue(Math.abs(shaft.getSpeed() - 120) < EPSILON,
                "A pi/5 TFC gearbox output must turn the facing Create shaft at signed 120 RPM");
            helper.assertTrue(Math.abs(Math.abs(blockEntity(helper, sideShaftPos, KineticBlockEntity.class)
                    .getSpeed()) - 120) < EPSILON,
                "A perpendicular TFC gearbox output must also drive a Create shaft");
            helper.assertTrue(Float.valueOf(32).equals(shaft.getOrCreateNetwork().sources.get(shaft)),
                "A TFC-driven shaft must provide 32 SU per RPM to its Create network");
            helper.getLevel().removeBlock(sourcePos, false);
        });
        helper.runAfterDelay(12, () -> {
            KineticBlockEntity shaft = blockEntity(helper, shaftPos, KineticBlockEntity.class);
            helper.assertTrue(shaft.getGeneratedSpeed() == 0 && shaft.getSpeed() == 0,
                "The Create shaft must stop without TFC gearbox rotation");
            placeTfcAxle(helper, gearboxPos, Direction.Axis.X);
            placeTfcMotor(helper, sourcePos, Direction.Axis.X, 32);
        });
        helper.runAfterDelay(18, () -> {
            helper.assertTrue(tfcRotation(helper, gearboxPos) != null
                    && blockEntity(helper, shaftPos, KineticBlockEntity.class).getSpeed() == 0,
                "Only a TFC gearbox, not a plain TFC axle, may output to Create devices");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 60)
    public static void gearboxLoopDoesNotSustainPower(GameTestHelper helper) {
        BlockPos motorPos = helper.absolutePos(new BlockPos(0, 2, 1));
        BlockPos tfcInputPos = helper.absolutePos(new BlockPos(1, 2, 2));
        BlockPos drivenShaftPos = helper.absolutePos(new BlockPos(3, 2, 2));
        placeCreateMotor(helper, motorPos, Direction.SOUTH, 120);
        placeCreateGearbox(helper, helper.absolutePos(new BlockPos(0, 2, 2)), Direction.Axis.Y);
        placeTfcGearbox(helper, tfcInputPos, Direction.WEST, Direction.EAST);
        placeTfcGearbox(helper, helper.absolutePos(new BlockPos(2, 2, 2)), Direction.WEST, Direction.EAST);
        placeCreateShaft(helper, drivenShaftPos, Direction.Axis.X);
        placeCreateGearbox(helper, helper.absolutePos(new BlockPos(4, 2, 2)), Direction.Axis.Y);
        placeCreateGearbox(helper, helper.absolutePos(new BlockPos(4, 2, 4)), Direction.Axis.Y);
        placeCreateGearbox(helper, helper.absolutePos(new BlockPos(0, 2, 4)), Direction.Axis.Y);
        placeCreateShaft(helper, helper.absolutePos(new BlockPos(4, 2, 3)), Direction.Axis.Z);
        placeCreateShaft(helper, helper.absolutePos(new BlockPos(0, 2, 3)), Direction.Axis.Z);
        for (int x = 1; x < 4; x++) {
            placeCreateShaft(helper, helper.absolutePos(new BlockPos(x, 2, 4)), Direction.Axis.X);
        }

        helper.runAfterDelay(20, () -> {
            Rotation tfcRotation = tfcRotation(helper, tfcInputPos);
            helper.assertTrue(tfcRotation != null && tfcRotation.speed() != 0
                    && blockEntity(helper, drivenShaftPos, KineticBlockEntity.class).getSpeed() != 0,
                "The externally powered loop must first run through both gearbox couplings");
            helper.getLevel().removeBlock(motorPos, false);
        });
        helper.runAfterDelay(50, () -> {
            Rotation tfcRotation = tfcRotation(helper, tfcInputPos);
            helper.assertTrue(tfcRotation == null || tfcRotation.speed() == 0,
                "The TFC side of a gearbox loop must stop once its external source is removed");
            helper.assertTrue(blockEntity(helper, drivenShaftPos, KineticBlockEntity.class).getSpeed() == 0,
                "The Create side of a gearbox loop must not sustain its own rotation");
            helper.succeed();
        });
    }

    private static final String CONFIG_BATCH = "poweredtfc_integration_config";

    @BeforeBatch(batch = CONFIG_BATCH)
    public static void configureIntegrationReport(ServerLevel level) throws ParserConfigurationException {
        IntegrationGameTests.configureReport(level);
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = CONFIG_BATCH, timeoutTicks = 240)
    public static void configKeysDefaultsBoundsBehaviorAndPersistence(GameTestHelper helper) {
        List<ModConfigSpec.ConfigValue<?>> values = configValues();
        helper.assertTrue(values.stream().map(value -> String.join(".", value.getPath())).toList().equals(List.of(
                "blaze_burner.smoulderingHeat", "blaze_burner.fadingHeat",
                "blaze_burner.kindledHeat", "blaze_burner.seethingHeat",
                "low_heated.basicBurnerHeat",
                "encased_fan.baseAir", "encased_fan.speedMultiplier",
                "encased_fan.fireHeat", "encased_fan.lavaHeat", "encased_fan.waterCoolingRate",
                "mechanical_converters.createToTfcStressImpact",
                "mechanical_converters.tfcToCreateStressCapacity")),
            "The common config must contain exactly the twelve specified integration keys");
        for (ModConfigSpec.ConfigValue<?> value : values) {
            ModConfigSpec.ValueSpec spec = value.getSpec();
            Object below = value == PoweredTFCConfig.SPEED_MULTIPLIER ? -0.1 : -1;
            Object above = value == PoweredTFCConfig.SPEED_MULTIPLIER ? 100.1 : 20000;
            helper.assertTrue(spec.test(value.getDefault()) && !spec.test(below) && !spec.test(above),
                value.getPath() + " must accept its default and reject values outside its range");
            helper.assertTrue(spec.test(spec.correct(below)) && spec.test(spec.correct(above)),
                value.getPath() + " must safely correct invalid values");
        }
        var path = FMLPaths.CONFIGDIR.get().resolve("poweredtfc-common.toml");
        Runnable restore = ConfigTestSupport.capture(path);
        try (CommentedFileConfig config = CommentedFileConfig.of(path)) {
            config.load();
            config.set("blaze_burner.smoulderingHeat", 81);
            config.set("blaze_burner.fadingHeat", 1101);
            config.set("blaze_burner.kindledHeat", 1301);
            config.set("blaze_burner.seethingHeat", 1801);
            config.set("low_heated.basicBurnerHeat", 401);
            config.set("encased_fan.baseAir", 101);
            config.set("encased_fan.speedMultiplier", 2.0);
            config.set("encased_fan.fireHeat", 300);
            config.set("encased_fan.lavaHeat", 1200);
            config.set("encased_fan.waterCoolingRate", 4.0);
            config.set("mechanical_converters.createToTfcStressImpact", 65);
            config.set("mechanical_converters.tfcToCreateStressCapacity", 66);
            config.save();
        }
        ConfigTestSupport.awaitConfig(helper, () -> PoweredTFCConfig.BASE_AIR.get() == 101
                && PoweredTFCConfig.SPEED_MULTIPLIER.get() == 2.0
                && PoweredTFCConfig.TFC_TO_CREATE_STRESS_CAPACITY.get() == 66,
            "The common config must reload before testing fixtures", 80, restore, () -> {
                placeConfigFixtures(helper);
                helper.runAfterDelay(12, () -> assertConfigPersistence(helper, restore));
            });
    }

    private static void assertConfigPersistence(GameTestHelper helper, Runnable restore) {
        try {
            assertConfiguredHeat(helper);
            CharcoalForgeBlockEntity forge = blockEntity(helper,
                helper.absolutePos(new BlockPos(4, 2, 0)), CharcoalForgeBlockEntity.class);
            int airBeforePush = forge.getAirTicks();
            EncasedFanAir.supplyAir(blockEntity(helper,
                helper.absolutePos(new BlockPos(3, 2, 0)), EncasedFanBlockEntity.class));
            helper.assertTrue(forge.getAirTicks() - airBeforePush == 229,
                "The fan must use reloaded baseAir and speedMultiplier values");
            KineticBlockEntity gearbox = blockEntity(helper,
                helper.absolutePos(new BlockPos(1, 2, 4)), KineticBlockEntity.class);
            KineticBlockEntity drivenShaft = blockEntity(helper,
                helper.absolutePos(new BlockPos(4, 2, 2)), KineticBlockEntity.class);
            helper.assertTrue(Float.valueOf(65).equals(
                    gearbox.getOrCreateNetwork().members.get(gearbox)),
                "The gearbox driving TFC must use the reloaded stress impact");
            helper.assertTrue(Float.valueOf(66).equals(
                    drivenShaft.getOrCreateNetwork().sources.get(drivenShaft)),
                "The TFC-driven shaft must use the reloaded stress capacity");
            PoweredTFCConfig.SPEC.save();
            PoweredTFCConfig.SPEC.afterReload();
            helper.assertTrue(PoweredTFCConfig.SMOULDERING_HEAT.get() == 81
                    && PoweredTFCConfig.FADING_HEAT.get() == 1101
                    && PoweredTFCConfig.KINDLED_HEAT.get() == 1301
                    && PoweredTFCConfig.SEETHING_HEAT.get() == 1801
                    && PoweredTFCConfig.BASIC_BURNER_HEAT.get() == 401
                    && PoweredTFCConfig.BASE_AIR.get() == 101
                    && PoweredTFCConfig.SPEED_MULTIPLIER.get() == 2.0
                    && PoweredTFCConfig.FIRE_HEAT.get() == 300
                    && PoweredTFCConfig.LAVA_HEAT.get() == 1200
                    && PoweredTFCConfig.WATER_COOLING_RATE.get() == 4.0
                    && PoweredTFCConfig.CREATE_TO_TFC_STRESS_IMPACT.get() == 65
                    && PoweredTFCConfig.TFC_TO_CREATE_STRESS_CAPACITY.get() == 66,
                "All integration values must remain active after a config reload");
            try (CommentedFileConfig saved = CommentedFileConfig.of(
                    FMLPaths.CONFIGDIR.get().resolve("poweredtfc-common.toml"))) {
                saved.load();
                helper.assertTrue(saved.<Integer>get("blaze_burner.smoulderingHeat") == 81
                        && saved.<Integer>get("low_heated.basicBurnerHeat") == 401
                        && saved.<Integer>get("mechanical_converters.createToTfcStressImpact") == 65,
                    "Saved integration values must persist in the common config file");
            }
            helper.assertTrue(Math.abs(MechanicalPowerConversion.rpmToRadiansPerTick(120)
                    - (float) Math.PI / 5) < EPSILON,
                "The gearbox conversion must preserve physical rotation units");
        } finally {
            restore.run();
        }
        helper.succeed();
    }

    private static void placeConfigFixtures(GameTestHelper helper) {
        BlockPos burnerPos = helper.absolutePos(new BlockPos(1, 1, 0));
        helper.getLevel().setBlockAndUpdate(burnerPos, AllBlocks.BLAZE_BURNER.getDefaultState()
            .setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING));
        helper.getLevel().setBlockAndUpdate(burnerPos.above(), TFCBlocks.CRUCIBLE.get().defaultBlockState());
        BlockPos fanPos = helper.absolutePos(new BlockPos(3, 2, 0));
        placeCreateMotor(helper, fanPos.west(), Direction.EAST, 64);
        helper.getLevel().setBlockAndUpdate(fanPos, AllBlocks.ENCASED_FAN.getDefaultState()
            .setValue(BlockStateProperties.FACING, Direction.EAST));
        helper.getLevel().setBlockAndUpdate(fanPos.east(), TFCBlocks.CHARCOAL_FORGE.get().defaultBlockState());
        BlockPos createGearboxPos = helper.absolutePos(new BlockPos(1, 2, 4));
        placeCreateMotor(helper, createGearboxPos.west(), Direction.EAST, 120);
        placeCreateGearbox(helper, createGearboxPos, Direction.Axis.Y);
        placeTfcAxle(helper, createGearboxPos.east(), Direction.Axis.X);
        BlockPos tfcGearboxPos = helper.absolutePos(new BlockPos(3, 2, 2));
        placeTfcMotor(helper, tfcGearboxPos.west(), Direction.Axis.X, 32);
        placeTfcGearbox(helper, tfcGearboxPos, Direction.WEST, Direction.EAST);
        placeCreateShaft(helper, tfcGearboxPos.east(), Direction.Axis.X);
    }

    private static void assertConfiguredHeat(GameTestHelper helper) {
        BlockPos burnerPos = helper.absolutePos(new BlockPos(1, 1, 0));
        BlazeBurnerBlockEntity burner = blockEntity(helper, burnerPos, BlazeBurnerBlockEntity.class);
        int[] expected = {81, 1101, 1301, 1801};
        BlazeBurnerBlock.HeatLevel[] levels = {
            BlazeBurnerBlock.HeatLevel.SMOULDERING, BlazeBurnerBlock.HeatLevel.FADING,
            BlazeBurnerBlock.HeatLevel.KINDLED, BlazeBurnerBlock.HeatLevel.SEETHING
        };
        for (int index = 0; index < levels.length; index++) {
            helper.getLevel().setBlockAndUpdate(burnerPos,
                burner.getBlockState().setValue(BlazeBurnerBlock.HEAT_LEVEL, levels[index]));
            BlazeBurnerHeat.supplyHeat(burner);
            var heat = helper.getLevel().getCapability(BlockCapabilities.HEAT, burnerPos.above(), Direction.DOWN);
            helper.assertTrue(heat != null && heat.getTemperature() <= expected[index]
                    && heat.getTemperature() >= expected[index] - 1,
                levels[index] + " must use its reloaded heat value");
        }
    }

    private static List<ModConfigSpec.ConfigValue<?>> configValues() {
        return List.of(PoweredTFCConfig.SMOULDERING_HEAT, PoweredTFCConfig.FADING_HEAT,
            PoweredTFCConfig.KINDLED_HEAT, PoweredTFCConfig.SEETHING_HEAT,
            PoweredTFCConfig.BASIC_BURNER_HEAT,
            PoweredTFCConfig.BASE_AIR, PoweredTFCConfig.SPEED_MULTIPLIER,
            PoweredTFCConfig.FIRE_HEAT, PoweredTFCConfig.LAVA_HEAT, PoweredTFCConfig.WATER_COOLING_RATE,
            PoweredTFCConfig.CREATE_TO_TFC_STRESS_IMPACT,
            PoweredTFCConfig.TFC_TO_CREATE_STRESS_CAPACITY);
    }

    private static void placeCreateMotor(GameTestHelper helper, BlockPos pos, Direction facing, int speed) {
        helper.getLevel().setBlockAndUpdate(pos, AllBlocks.CREATIVE_MOTOR.getDefaultState()
            .setValue(BlockStateProperties.FACING, facing));
        setCreateMotorSpeed(helper, pos, speed);
    }

    private static void setCreateMotorSpeed(GameTestHelper helper, BlockPos pos, int speed) {
        blockEntity(helper, pos, CreativeMotorBlockEntity.class).generatedSpeed.setValue(speed);
    }

    private static void placeTfcMotor(GameTestHelper helper, BlockPos pos, Direction.Axis axis, int step) {
        helper.getLevel().setBlockAndUpdate(pos, TFCBlocks.CREATIVE_MOTOR.get().defaultBlockState()
            .setValue(CreativeRotationBlock.AXIS, axis));
        CreativeRotationBlockEntity motor = blockEntity(helper, pos, CreativeRotationBlockEntity.class);
        CompoundTag tag = motor.saveWithoutMetadata(helper.getLevel().registryAccess());
        tag.putInt("step", step);
        motor.loadWithComponents(tag, helper.getLevel().registryAccess());
    }

    private static void placeTfcAxle(GameTestHelper helper, BlockPos pos, Direction.Axis axis) {
        helper.getLevel().setBlockAndUpdate(pos, tfcBlock(helper, "wood/axle/oak").defaultBlockState()
            .setValue(BlockStateProperties.AXIS, axis));
    }

    private static void placeTfcGearbox(GameTestHelper helper, BlockPos pos, Direction... faces) {
        BlockState state = DirectionPropertyBlock.setAllDirections(
            tfcBlock(helper, "wood/gear_box/oak").defaultBlockState(), false);
        for (Direction face : faces) {
            state = state.setValue(DirectionPropertyBlock.getProperty(face), true);
        }
        helper.getLevel().setBlockAndUpdate(pos, state);
    }

    private static Block tfcBlock(GameTestHelper helper, String path) {
        return helper.getLevel().registryAccess().registryOrThrow(Registries.BLOCK)
            .get(ResourceLocation.fromNamespaceAndPath("tfc", path));
    }

    @Nullable
    private static Rotation tfcRotation(GameTestHelper helper, BlockPos pos) {
        return blockEntity(helper, pos, RotatingBlockEntity.class).getRotationNode().rotation();
    }

    private static void placeCreateGearbox(GameTestHelper helper, BlockPos pos, Direction.Axis axis) {
        helper.getLevel().setBlockAndUpdate(pos,
            AllBlocks.GEARBOX.getDefaultState().setValue(BlockStateProperties.AXIS, axis));
    }

    private static void placeCreateShaft(GameTestHelper helper, BlockPos pos, Direction.Axis axis) {
        helper.getLevel().setBlockAndUpdate(pos, AllBlocks.SHAFT.getDefaultState()
            .setValue(BlockStateProperties.AXIS, axis));
    }

    private static <T> T blockEntity(GameTestHelper helper, BlockPos pos, Class<T> type) {
        return type.cast(helper.getLevel().getBlockEntity(pos));
    }

    private GearboxPowerGameTests() {
    }
}
