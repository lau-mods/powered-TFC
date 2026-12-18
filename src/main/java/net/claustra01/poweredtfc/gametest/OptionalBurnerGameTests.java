package net.claustra01.poweredtfc.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import net.claustra01.poweredtfc.PoweredTFC;
import net.claustra01.poweredtfc.compat.createlowheated.BasicBurnerHeat;
import net.claustra01.poweredtfc.compat.moreburners.ElectricBurnerHeat;
import net.claustra01.poweredtfc.config.PoweredTFCConfig;
import net.claustra01.poweredtfc.heat.BlazeBurnerHeat;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.capabilities.BlockCapabilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder(PoweredTFC.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OptionalBurnerGameTests {
    private static final float EPSILON = 0.001f;

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 120)
    public static void basicBurnerLitAboveOnlyAndCooling(GameTestHelper helper) {
        if (!isPresent(BasicBurnerHeat.BLOCK_ID)) {
            helper.succeed();
            return;
        }
        BlockPos burnerPos = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos abovePos = burnerPos.above();
        BlockPos sidePos = burnerPos.east();
        Level level = helper.getLevel();
        level.setBlockAndUpdate(burnerPos, BuiltInRegistries.BLOCK.get(BasicBurnerHeat.BLOCK_ID).defaultBlockState());
        level.setBlockAndUpdate(abovePos, TFCBlocks.CRUCIBLE.get().defaultBlockState());
        level.setBlockAndUpdate(sidePos, TFCBlocks.CRUCIBLE.get().defaultBlockState());
        BooleanProperty lit = litProperty(level.getBlockState(burnerPos));
        helper.assertTrue(lit != null, "Basic Burner must expose a lit block state");
        fuelBasicBurner(helper, burnerPos);
        ignite(helper, burnerPos, Items.FLINT_AND_STEEL);
        helper.assertTrue(isLit(helper, burnerPos, lit), "Using a starter on a fueled Basic Burner must ignite it");

        int[] blazeConfig = saveBlazeConfig();
        List<Step> steps = new ArrayList<>();
        steps.add(new Step(2, () -> {
            assertApprox(helper, abovePos, 400, "A lit Basic Burner must heat the crucible directly above");
            assertApprox(helper, sidePos, 0, "A Basic Burner must not heat side crucibles");
            PoweredTFCConfig.SMOULDERING_HEAT.set(99);
            PoweredTFCConfig.FADING_HEAT.set(999);
            PoweredTFCConfig.KINDLED_HEAT.set(1200);
            PoweredTFCConfig.SEETHING_HEAT.set(1700);
            PoweredTFCConfig.SPEC.afterReload();
        }));
        steps.add(new Step(2, () -> {
            try {
                assertApprox(helper, abovePos, 400,
                    "Changing Blaze Burner heat settings must not change Basic Burner heat");
                assertApprox(helper, sidePos, 0, "Changing Blaze Burner heat settings must not heat the side");
            } finally {
                restoreBlazeConfig(blazeConfig);
            }
        }));
        steps.add(new Step(2, () -> {
            extinguish(helper, burnerPos, lit);
            helper.assertTrue(!isLit(helper, burnerPos, lit), "Basic Burner must be extinguished");
        }));
        steps.add(new Step(45, () -> {
            var heat = level.getCapability(BlockCapabilities.HEAT, abovePos, Direction.DOWN);
            helper.assertTrue(heat != null && heat.getTemperature() < 400f,
                "An unlit Basic Burner must stop supplying heat and let the crucible cool");
            helper.succeed();
        }));
        runSteps(helper, steps, 0);
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 90)
    public static void basicBurnerOptionalInstallKeepsBlazeStages(GameTestHelper helper) {
        if (isPresent(BasicBurnerHeat.BLOCK_ID)) {
            BlockPos optionalPos = helper.absolutePos(new BlockPos(5, 2, 2));
            Block optionalBlock = BuiltInRegistries.BLOCK.get(BasicBurnerHeat.BLOCK_ID);
            helper.getLevel().setBlockAndUpdate(optionalPos, optionalBlock.defaultBlockState());
            helper.assertTrue(helper.getLevel().getBlockState(optionalPos).is(optionalBlock),
                "Create Low-Heated Basic Burner must be available in the optional configuration");
        }
        runBlazeStageCheck(helper);
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 600)
    public static void basicBurnerHeatConfigReloadAndDefaults(GameTestHelper helper) {
        helper.assertTrue(PoweredTFCConfig.BASIC_BURNER_HEAT.getDefault() == 400,
            "low_heated.basicBurnerHeat must default to 400");
        var spec = PoweredTFCConfig.BASIC_BURNER_HEAT.getSpec();
        helper.assertTrue(spec.test(400) && !spec.test(-1) && !spec.test(10001),
            "low_heated.basicBurnerHeat must be bounded to 0..10000");
        helper.assertTrue(PoweredTFCConfig.SMOULDERING_HEAT.getDefault() == 80
                && PoweredTFCConfig.FADING_HEAT.getDefault() == 1100
                && PoweredTFCConfig.KINDLED_HEAT.getDefault() == 1300
                && PoweredTFCConfig.SEETHING_HEAT.getDefault() == 1800
                && PoweredTFCConfig.BASE_AIR.getDefault() == 100
                && PoweredTFCConfig.SPEED_MULTIPLIER.getDefault() == 1.0
                && PoweredTFCConfig.CREATE_TO_TFC_STRESS_IMPACT.getDefault() == 32
                && PoweredTFCConfig.TFC_TO_CREATE_STRESS_CAPACITY.getDefault() == 32,
            "Adding low_heated must preserve the existing eight defaults");
        if (!isPresent(BasicBurnerHeat.BLOCK_ID)) {
            helper.succeed();
            return;
        }

        Path configFile = FMLPaths.CONFIGDIR.get().resolve("poweredtfc-common.toml");
        int[] original = saveAllConfig();
        byte[] originalBytes = readFileBytes(configFile);
        Runnable restore = () -> {
            restoreAllConfig(original);
            writeFileBytes(configFile, originalBytes);
        };
        BlockPos burnerPos = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos abovePos = burnerPos.above();
        Level level = helper.getLevel();
        level.setBlockAndUpdate(burnerPos, BuiltInRegistries.BLOCK.get(BasicBurnerHeat.BLOCK_ID).defaultBlockState());
        blockCrucible(helper, abovePos);
        BooleanProperty lit = litProperty(level.getBlockState(burnerPos));
        helper.assertTrue(lit != null, "Basic Burner must expose a lit block state");
        fuelBasicBurner(helper, burnerPos);
        ignite(helper, burnerPos, Items.FLINT_AND_STEEL);
        helper.assertTrue(isLit(helper, burnerPos, lit), "Basic Burner must ignite for the config test");

        helper.runAfterDelay(2, () -> {
            PoweredTFCConfig.SMOULDERING_HEAT.set(91);
            PoweredTFCConfig.FADING_HEAT.set(1111);
            PoweredTFCConfig.KINDLED_HEAT.set(1311);
            PoweredTFCConfig.SEETHING_HEAT.set(1811);
            PoweredTFCConfig.BASE_AIR.set(105);
            PoweredTFCConfig.SPEED_MULTIPLIER.set(1.5);
            PoweredTFCConfig.CREATE_TO_TFC_STRESS_IMPACT.set(33);
            PoweredTFCConfig.TFC_TO_CREATE_STRESS_CAPACITY.set(34);
            PoweredTFCConfig.BASIC_BURNER_HEAT.set(450);
            PoweredTFCConfig.SPEC.afterReload();
            writeOldCommonConfig(configFile);
            awaitConfig(helper, () -> PoweredTFCConfig.SMOULDERING_HEAT.get() == 80
                    && PoweredTFCConfig.FADING_HEAT.get() == 1100
                    && PoweredTFCConfig.KINDLED_HEAT.get() == 1300
                    && PoweredTFCConfig.SEETHING_HEAT.get() == 1800
                    && PoweredTFCConfig.BASE_AIR.get() == 100
                    && PoweredTFCConfig.SPEED_MULTIPLIER.get() == 1.0
                    && PoweredTFCConfig.CREATE_TO_TFC_STRESS_IMPACT.get() == 32
                    && PoweredTFCConfig.TFC_TO_CREATE_STRESS_CAPACITY.get() == 32
                    && PoweredTFCConfig.BASIC_BURNER_HEAT.get() == 400,
                "An existing eight-key config must keep its values and default basicBurnerHeat to 400",
                80, restore, () -> helper.runAfterDelay(2, () -> {
                    try {
                        assertApprox(helper, abovePos, 400, "Default Basic Burner heat must be 400");
                        setFileBasicHeat(configFile, 600);
                    } catch (Throwable failure) {
                        restore.run();
                        throw failure;
                    }
                    awaitConfig(helper, () -> PoweredTFCConfig.BASIC_BURNER_HEAT.get() == 600,
                        "Reloading the config file must apply basicBurnerHeat 600", 80, restore,
                        () -> helper.runAfterDelay(2, () -> {
                            try {
                                assertApprox(helper, abovePos, 600,
                                    "A lit Basic Burner must use the reloaded 600 degree heat");
                                setFileBasicHeat(configFile, 0);
                            } catch (Throwable failure) {
                                restore.run();
                                throw failure;
                            }
                            awaitConfig(helper, () -> PoweredTFCConfig.BASIC_BURNER_HEAT.get() == 0,
                                "Reloading the config file must apply basicBurnerHeat 0", 80, restore,
                                () -> {
                                    level.setBlockAndUpdate(abovePos, Blocks.AIR.defaultBlockState());
                                    blockCrucible(helper, abovePos);
                                    helper.runAfterDelay(2, () -> {
                                        try {
                                            var heat = level.getCapability(BlockCapabilities.HEAT, abovePos,
                                                Direction.DOWN);
                                            helper.assertTrue(heat != null && heat.getTemperature() <= 0.1f,
                                                "A zero Basic Burner heat setting must stop heat supply while lit");
                                            checkBlazeStages(helper, helper.absolutePos(new BlockPos(2, 2, 4)),
                                                helper.absolutePos(new BlockPos(2, 3, 4)));
                                        } finally {
                                            restore.run();
                                            helper.succeed();
                                        }
                                    });
                                });
                        }));
                }));
        });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 60)
    public static void basicBurnerTfcIgnitersTag(GameTestHelper helper) {
        TagKey<Item> starters = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("createlowheated", "burner_starters"));
        for (String path : new String[] {"tfc:firestarter", "tfc:flint_and_pyrite"}) {
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(path));
            helper.assertTrue(item != Items.AIR && new ItemStack(item).is(starters),
                path + " must be a Basic Burner starter");
        }
        boolean present = isPresent(BasicBurnerHeat.BLOCK_ID);
        if (present) {
            helper.assertTrue(new ItemStack(Items.FLINT_AND_STEEL).is(starters),
                "The pre-existing flint_and_steel starter must remain in the tag");
            Level level = helper.getLevel();
            Item[] igniters = {BuiltInRegistries.ITEM.get(ResourceLocation.parse("tfc:firestarter")),
                BuiltInRegistries.ITEM.get(ResourceLocation.parse("tfc:flint_and_pyrite")),
                Items.FLINT_AND_STEEL};
            BlockPos[] burners = new BlockPos[igniters.length];
            for (int index = 0; index < igniters.length; index++) {
                BlockPos burnerPos = helper.absolutePos(new BlockPos(1 + index * 2, 2, 2));
                burners[index] = burnerPos;
                level.setBlockAndUpdate(burnerPos,
                    BuiltInRegistries.BLOCK.get(BasicBurnerHeat.BLOCK_ID).defaultBlockState());
                level.setBlockAndUpdate(burnerPos.above(), TFCBlocks.CRUCIBLE.get().defaultBlockState());
                helper.assertTrue(litProperty(level.getBlockState(burnerPos)) != null,
                    "Basic Burner must expose a lit block state");
                fuelBasicBurner(helper, burnerPos);
                ignite(helper, burnerPos, igniters[index]);
            }
            helper.runAfterDelay(3, () -> {
                for (int index = 0; index < burners.length; index++) {
                    BooleanProperty lit = litProperty(level.getBlockState(burners[index]));
                    helper.assertTrue(lit != null && level.getBlockState(burners[index]).getValue(lit),
                        igniters[index] + " must ignite the Basic Burner");
                    assertApprox(helper, burners[index].above(), 400,
                        igniters[index] + " must start above heat supply");
                }
                helper.succeed();
            });
        } else {
            helper.succeed();
        }
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 80)
    public static void electricBurnerChargeUpgradeAndPosition(GameTestHelper helper) {
        helper.assertTrue(Math.abs(ElectricBurnerHeat.computeTemperature(0, 1000, false, 0)) < EPSILON,
            "An Electric Burner with no stored heat must supply no heat");
        helper.assertTrue(Math.abs(ElectricBurnerHeat.computeTemperature(500, 1000, false, 0) - 650) < EPSILON,
            "A normal Electric Burner at half charge must supply 650 degrees");
        helper.assertTrue(Math.abs(ElectricBurnerHeat.computeTemperature(1000, 1000, false, 0) - 1300) < EPSILON,
            "A normal Electric Burner at full charge must supply 1300 degrees");
        helper.assertTrue(Math.abs(ElectricBurnerHeat.computeTemperature(500, 1000, true, 0) - 900) < EPSILON,
            "An upgraded Electric Burner at half charge must supply 900 degrees");
        helper.assertTrue(Math.abs(ElectricBurnerHeat.computeTemperature(1000, 1000, true, 0) - 1800) < EPSILON,
            "An upgraded Electric Burner at full charge must supply 1800 degrees");
        if (!isPresent(ElectricBurnerHeat.BLOCK_ID)) {
            helper.succeed();
            return;
        }
        Level level = helper.getLevel();
        BlockPos normalPos = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos upgradedPos = helper.absolutePos(new BlockPos(5, 2, 2));
        placeElectricBurner(helper, normalPos, false);
        placeElectricBurner(helper, upgradedPos, true);
        List<Step> steps = new ArrayList<>();
        steps.add(new Step(1, () -> {
            setCharge(helper, normalPos, 0);
            setCharge(helper, upgradedPos, 0);
        }));
        steps.add(new Step(1, () -> {
            assertApprox(helper, normalPos.above(), 0, "0% normal Electric Burner must not supply heat");
            assertApprox(helper, upgradedPos.above(), 0, "0% upgraded Electric Burner must not supply heat");
            setCharge(helper, normalPos, 0.5);
            setCharge(helper, upgradedPos, 0.5);
        }));
        steps.add(new Step(1, () -> {
            assertNear(helper, normalPos.above(), 650, 25, "50% normal Electric Burner must supply 650 degrees");
            assertNear(helper, upgradedPos.above(), 900, 30, "50% upgraded Electric Burner must supply 900 degrees");
            assertApprox(helper, normalPos.east(), 0, "Electric Burner must not heat a side crucible");
            assertApprox(helper, upgradedPos.east(), 0, "Upgraded Electric Burner must not heat a side crucible");
            setCharge(helper, normalPos, 1.0);
            setCharge(helper, upgradedPos, 1.0);
        }));
        steps.add(new Step(1, () -> {
            assertNear(helper, normalPos.above(), 1300, 40,
                "100% normal Electric Burner must supply 1300 degrees");
            assertNear(helper, upgradedPos.above(), 1800, 50,
                "100% upgraded Electric Burner must supply 1800 degrees");
            assertApprox(helper, normalPos.east(), 0, "Electric Burner must not heat a side crucible");
            assertApprox(helper, upgradedPos.east(), 0, "Upgraded Electric Burner must not heat a side crucible");
            helper.succeed();
        }));
        runSteps(helper, steps, 0);
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 80)
    public static void electricBurnerRedstoneCapAndRelease(GameTestHelper helper) {
        helper.assertTrue(Math.abs(ElectricBurnerHeat.computeTemperature(1000, 1000, false, 8) - 650) < EPSILON,
            "Signal 8 must cap a normal Electric Burner at 650 degrees");
        helper.assertTrue(Math.abs(ElectricBurnerHeat.computeTemperature(1000, 1000, true, 8) - 900) < EPSILON,
            "Signal 8 must cap an upgraded Electric Burner at 900 degrees");
        helper.assertTrue(Math.abs(ElectricBurnerHeat.computeTemperature(1000, 1000, false, 0) - 1300) < EPSILON,
            "Releasing the signal must restore normal Electric Burner output to 1300 degrees");
        helper.assertTrue(Math.abs(ElectricBurnerHeat.computeTemperature(1000, 1000, true, 0) - 1800) < EPSILON,
            "Releasing the signal must restore upgraded Electric Burner output to 1800 degrees");
        if (!isPresent(ElectricBurnerHeat.BLOCK_ID)) {
            helper.succeed();
            return;
        }
        Level level = helper.getLevel();
        BlockPos normalPos = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos upgradedPos = helper.absolutePos(new BlockPos(5, 2, 2));
        placeElectricBurner(helper, normalPos, false);
        placeElectricBurner(helper, upgradedPos, true);
        List<Step> steps = new ArrayList<>();
        steps.add(new Step(1, () -> {
            setCharge(helper, normalPos, 1.0);
            setCharge(helper, upgradedPos, 1.0);
        }));
        steps.add(new Step(1, () -> {
            setRedstoneSignal(level, normalPos.north(), 8);
            setRedstoneSignal(level, upgradedPos.north(), 8);
            setCharge(helper, normalPos, 1.0);
            setCharge(helper, upgradedPos, 1.0);
        }));
        steps.add(new Step(1, () -> {
            assertNear(helper, normalPos.above(), 650, 25,
                "Signal strength 8 must cap the normal Electric Burner at 650 degrees");
            assertNear(helper, upgradedPos.above(), 900, 30,
                "Signal strength 8 must cap the upgraded Electric Burner at 900 degrees");
            setRedstoneSignal(level, normalPos.north(), 0);
            setRedstoneSignal(level, upgradedPos.north(), 0);
            setCharge(helper, normalPos, 1.0);
            setCharge(helper, upgradedPos, 1.0);
        }));
        steps.add(new Step(1, () -> {
            assertNear(helper, normalPos.above(), 1300, 40,
                "Releasing the signal must restore the normal Electric Burner to 1300 degrees");
            assertNear(helper, upgradedPos.above(), 1800, 50,
                "Releasing the signal must restore the upgraded Electric Burner to 1800 degrees");
            helper.succeed();
        }));
        runSteps(helper, steps, 0);
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 80)
    public static void electricBurnerUpperHeatConfig(GameTestHelper helper) {
        int originalKindled = PoweredTFCConfig.KINDLED_HEAT.get();
        int originalSeething = PoweredTFCConfig.SEETHING_HEAT.get();
        int[] original = {originalKindled, originalSeething};
        helper.assertTrue(Math.abs(ElectricBurnerHeat.computeTemperature(1000, 1000, false, 0) - 1300) < EPSILON,
            "Normal Electric Burner default upper limit must be kindledHeat");
        helper.assertTrue(Math.abs(ElectricBurnerHeat.computeTemperature(1000, 1000, true, 0) - 1800) < EPSILON,
            "Upgraded Electric Burner default upper limit must be seethingHeat");
        if (!isPresent(ElectricBurnerHeat.BLOCK_ID)) {
            helper.succeed();
            return;
        }
        Level level = helper.getLevel();
        BlockPos normalPos = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos upgradedPos = helper.absolutePos(new BlockPos(5, 2, 2));
        placeElectricBurner(helper, normalPos, false);
        placeElectricBurner(helper, upgradedPos, true);
        List<Step> steps = new ArrayList<>();
        steps.add(new Step(1, () -> {
            setCharge(helper, normalPos, 1.0);
            setCharge(helper, upgradedPos, 1.0);
            PoweredTFCConfig.KINDLED_HEAT.set(1200);
            PoweredTFCConfig.SEETHING_HEAT.set(1600);
            PoweredTFCConfig.SPEC.afterReload();
        }));
        steps.add(new Step(1, () -> {
            setCharge(helper, normalPos, 1.0);
            setCharge(helper, upgradedPos, 1.0);
        }));
        steps.add(new Step(1, () -> {
            assertNear(helper, normalPos.above(), 1200, 40,
                "Normal Electric Burner must switch to reloaded kindledHeat 1200");
            assertNear(helper, upgradedPos.above(), 1600, 50,
                "Upgraded Electric Burner must switch to reloaded seethingHeat 1600");
            PoweredTFCConfig.KINDLED_HEAT.set(0);
            PoweredTFCConfig.SEETHING_HEAT.set(0);
            PoweredTFCConfig.SPEC.afterReload();
            level.setBlockAndUpdate(normalPos.above(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(normalPos.above(), TFCBlocks.CRUCIBLE.get().defaultBlockState());
            level.setBlockAndUpdate(upgradedPos.above(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(upgradedPos.above(), TFCBlocks.CRUCIBLE.get().defaultBlockState());
        }));
        steps.add(new Step(2, () -> {
            try {
                var normalHeat = level.getCapability(BlockCapabilities.HEAT, normalPos.above(), Direction.DOWN);
                var upgradedHeat = level.getCapability(BlockCapabilities.HEAT, upgradedPos.above(), Direction.DOWN);
                helper.assertTrue(normalHeat != null && normalHeat.getTemperature() <= 0.1f
                        && upgradedHeat != null && upgradedHeat.getTemperature() <= 0.1f,
                    "Zero Electric Burner upper heat settings must stop all heat supply");
            } finally {
                restoreUpperConfig(original);
                helper.succeed();
            }
        }));
        runSteps(helper, steps, 0);
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 90)
    public static void electricBurnerOptionalInstallKeepsBlazeStages(GameTestHelper helper) {
        if (isPresent(ElectricBurnerHeat.BLOCK_ID)) {
            BlockPos optionalPos = helper.absolutePos(new BlockPos(5, 2, 2));
            Block optionalBlock = BuiltInRegistries.BLOCK.get(ElectricBurnerHeat.BLOCK_ID);
            helper.getLevel().setBlockAndUpdate(optionalPos, optionalBlock.defaultBlockState());
            helper.assertTrue(helper.getLevel().getBlockState(optionalPos).is(optionalBlock),
                "More Create Burners Electric Burner must be available in the optional configuration");
        }
        runBlazeStageCheck(helper);
    }

    private static void runBlazeStageCheck(GameTestHelper helper) {
        BlockPos burnerPos = helper.absolutePos(new BlockPos(2, 1, 2));
        BlockPos targetPos = burnerPos.above();
        helper.getLevel().setBlockAndUpdate(burnerPos, AllBlocks.BLAZE_BURNER.getDefaultState()
            .setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING));
        blockCrucible(helper, targetPos);
        List<Step> steps = new ArrayList<>();
        steps.add(new Step(2, () -> {
            assertApprox(helper, targetPos, 80, "Smouldering must still supply 80 degrees");
            setBurnerStage(helper, burnerPos, BlazeBurnerBlock.HeatLevel.FADING);
        }));
        steps.add(new Step(2, () -> {
            assertApprox(helper, targetPos, 1100, "Fading must still supply 1100 degrees");
            setBurnerStage(helper, burnerPos, BlazeBurnerBlock.HeatLevel.KINDLED);
        }));
        steps.add(new Step(2, () -> {
            assertApprox(helper, targetPos, 1300, "Kindled must still supply 1300 degrees");
            setBurnerStage(helper, burnerPos, BlazeBurnerBlock.HeatLevel.SEETHING);
        }));
        steps.add(new Step(2, () -> {
            assertApprox(helper, targetPos, 1800, "Seething must still supply 1800 degrees");
            setBurnerStage(helper, burnerPos, BlazeBurnerBlock.HeatLevel.NONE);
        }));
        steps.add(new Step(45, () -> {
            var heat = helper.getLevel().getCapability(BlockCapabilities.HEAT, targetPos, Direction.DOWN);
            helper.assertTrue(heat != null && heat.getTemperature() < 1800f,
                "A stopped Blaze Burner must stop supplying heat and let the crucible cool");
            helper.succeed();
        }));
        runSteps(helper, steps, 0);
    }

    private static void checkBlazeStages(GameTestHelper helper, BlockPos burnerPos, BlockPos targetPos) {
        helper.getLevel().setBlockAndUpdate(burnerPos, AllBlocks.BLAZE_BURNER.getDefaultState()
            .setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING));
        blockCrucible(helper, targetPos);
        BlazeBurnerBlockEntity burner = (BlazeBurnerBlockEntity) helper.getLevel().getBlockEntity(burnerPos);
        int[] expected = {80, 1100, 1300, 1800};
        BlazeBurnerBlock.HeatLevel[] levels = {
            BlazeBurnerBlock.HeatLevel.SMOULDERING, BlazeBurnerBlock.HeatLevel.FADING,
            BlazeBurnerBlock.HeatLevel.KINDLED, BlazeBurnerBlock.HeatLevel.SEETHING
        };
        for (int index = 0; index < levels.length; index++) {
            helper.getLevel().setBlockAndUpdate(burnerPos,
                burner.getBlockState().setValue(BlazeBurnerBlock.HEAT_LEVEL, levels[index]));
            BlazeBurnerHeat.supplyHeat(burner);
            assertApprox(helper, targetPos, expected[index],
                levels[index] + " must keep its configured heat");
        }
    }

    private static void placeElectricBurner(GameTestHelper helper, BlockPos pos, boolean upgraded) {
        helper.getLevel().setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(ElectricBurnerHeat.BLOCK_ID)
            .defaultBlockState());
        if (upgraded) {
            helper.assertTrue(setUpgraded(helper.getLevel(), pos),
                "Electric Burner must expose an upgradable block state");
        }
        blockCrucible(helper, pos.above());
        blockCrucible(helper, pos.east());
    }

    private static boolean setUpgraded(Level level, BlockPos pos) {
        return MoreBurnersTestSupport.setUpgraded(level, pos);
    }

    private static void setCharge(GameTestHelper helper, BlockPos pos, double ratio) {
        MoreBurnersTestSupport.setCharge(helper.getLevel(), pos, ratio);
    }

    private static void setRedstoneSignal(Level level, BlockPos pos, int power) {
        BlockState state = power <= 0 ? Blocks.AIR.defaultBlockState()
            : Blocks.REDSTONE_WIRE.defaultBlockState().setValue(BlockStateProperties.POWER, power);
        level.getChunkAt(pos).setBlockState(pos, state, false);
    }

    private static void fuelBasicBurner(GameTestHelper helper, BlockPos pos) {
        Level level = helper.getLevel();
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        boolean fueled = false;
        if (handler != null) {
            for (int slot = 0; slot < handler.getSlots() && !fueled; slot++) {
                for (Item fuel : new Item[] {Items.COAL, Items.CHARCOAL}) {
                    ItemStack remainder = handler.insertItem(slot, new ItemStack(fuel), false);
                    if (remainder.isEmpty()) {
                        fueled = true;
                        break;
                    }
                }
            }
        }
        if (!fueled) {
            useOn(level, pos, Items.COAL);
        }
    }

    private static void ignite(GameTestHelper helper, BlockPos pos, Item starter) {
        useOn(helper.getLevel(), pos, starter);
    }

    private static void extinguish(GameTestHelper helper, BlockPos pos, BooleanProperty lit) {
        Level level = helper.getLevel();
        FakePlayer player = FakePlayerFactory.getMinecraft((ServerLevel) level);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        BlockState state = level.getBlockState(pos);
        state.useWithoutItem(level, player, hit);
        state = level.getBlockState(pos);
        if (state.hasProperty(lit) && state.getValue(lit)) {
            level.setBlockAndUpdate(pos, state.setValue(lit, false));
        }
    }

    private static void useOn(Level level, BlockPos pos, Item item) {
        FakePlayer player = FakePlayerFactory.getMinecraft((ServerLevel) level);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        BlockState state = level.getBlockState(pos);
        state.useItemOn(player.getItemInHand(InteractionHand.MAIN_HAND), level, player,
            InteractionHand.MAIN_HAND, hit);
    }

    private static BooleanProperty litProperty(BlockState state) {
        for (String name : new String[] {"lit", "burning", "active", "ignited"}) {
            for (Property<?> property : state.getProperties()) {
                if (property instanceof BooleanProperty booleanProperty
                    && property.getName().equalsIgnoreCase(name)) {
                    return booleanProperty;
                }
            }
        }
        return null;
    }

    private static boolean isLit(GameTestHelper helper, BlockPos pos, BooleanProperty lit) {
        BlockState state = helper.getLevel().getBlockState(pos);
        return state.hasProperty(lit) && state.getValue(lit);
    }

    private static boolean isPresent(ResourceLocation id) {
        return BuiltInRegistries.BLOCK.get(id) != Blocks.AIR;
    }

    private static void blockCrucible(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().setBlockAndUpdate(pos, TFCBlocks.CRUCIBLE.get().defaultBlockState());
    }

    private static void setBurnerStage(GameTestHelper helper, BlockPos pos,
        BlazeBurnerBlock.HeatLevel heatLevel) {
        BlazeBurnerBlockEntity burner = (BlazeBurnerBlockEntity) helper.getLevel().getBlockEntity(pos);
        CompoundTag fuel = new CompoundTag();
        fuel.putInt("fuelLevel", switch (heatLevel) {
            case NONE -> 0;
            case SEETHING -> 2;
            default -> 1;
        });
        fuel.putInt("burnTimeRemaining", switch (heatLevel) {
            case NONE -> 0;
            case FADING -> 100;
            default -> 1000;
        });
        burner.loadWithComponents(fuel, helper.getLevel().registryAccess());
        burner.updateBlockState();
    }

    private static void assertApprox(GameTestHelper helper, BlockPos pos, float expected, String message) {
        assertNear(helper, pos, expected, 1.5f, message);
    }

    private static void assertNear(GameTestHelper helper, BlockPos pos, float expected, float tolerance,
        String message) {
        var heat = helper.getLevel().getCapability(BlockCapabilities.HEAT, pos, Direction.DOWN);
        helper.assertTrue(heat != null && Math.abs(heat.getTemperature() - expected) <= tolerance,
            message + ", expected " + expected + " but got "
                + (heat == null ? "no heat capability" : heat.getTemperature()));
    }

    private static int[] saveBlazeConfig() {
        return new int[] {
            PoweredTFCConfig.SMOULDERING_HEAT.get(), PoweredTFCConfig.FADING_HEAT.get(),
            PoweredTFCConfig.KINDLED_HEAT.get(), PoweredTFCConfig.SEETHING_HEAT.get()
        };
    }

    private static void restoreBlazeConfig(int[] values) {
        PoweredTFCConfig.SMOULDERING_HEAT.set(values[0]);
        PoweredTFCConfig.FADING_HEAT.set(values[1]);
        PoweredTFCConfig.KINDLED_HEAT.set(values[2]);
        PoweredTFCConfig.SEETHING_HEAT.set(values[3]);
        PoweredTFCConfig.SPEC.afterReload();
    }

    private static void restoreUpperConfig(int[] values) {
        PoweredTFCConfig.KINDLED_HEAT.set(values[0]);
        PoweredTFCConfig.SEETHING_HEAT.set(values[1]);
        PoweredTFCConfig.SPEC.afterReload();
    }

    private static int[] saveAllConfig() {
        return new int[] {
            PoweredTFCConfig.SMOULDERING_HEAT.get(), PoweredTFCConfig.FADING_HEAT.get(),
            PoweredTFCConfig.KINDLED_HEAT.get(), PoweredTFCConfig.SEETHING_HEAT.get(),
            PoweredTFCConfig.BASIC_BURNER_HEAT.get(), PoweredTFCConfig.BASE_AIR.get(),
            (int) Math.round(PoweredTFCConfig.SPEED_MULTIPLIER.get()),
            PoweredTFCConfig.CREATE_TO_TFC_STRESS_IMPACT.get(),
            PoweredTFCConfig.TFC_TO_CREATE_STRESS_CAPACITY.get()
        };
    }

    private static void restoreAllConfig(int[] values) {
        PoweredTFCConfig.SMOULDERING_HEAT.set(values[0]);
        PoweredTFCConfig.FADING_HEAT.set(values[1]);
        PoweredTFCConfig.KINDLED_HEAT.set(values[2]);
        PoweredTFCConfig.SEETHING_HEAT.set(values[3]);
        PoweredTFCConfig.BASIC_BURNER_HEAT.set(values[4]);
        PoweredTFCConfig.BASE_AIR.set(values[5]);
        PoweredTFCConfig.SPEED_MULTIPLIER.set((double) values[6]);
        PoweredTFCConfig.CREATE_TO_TFC_STRESS_IMPACT.set(values[7]);
        PoweredTFCConfig.TFC_TO_CREATE_STRESS_CAPACITY.set(values[8]);
        PoweredTFCConfig.SPEC.afterReload();
    }

    private static void writeOldCommonConfig(Path path) {
        try {
            Files.writeString(path, """
                [blaze_burner]
                smoulderingHeat = 80
                fadingHeat = 1100
                kindledHeat = 1300
                seethingHeat = 1800

                [encased_fan]
                baseAir = 100
                speedMultiplier = 1.0

                [mechanical_converters]
                createToTfcStressImpact = 32
                tfcToCreateStressCapacity = 32
                """);
        } catch (IOException exception) {
            throw new RuntimeException(exception);
        }
    }

    private static void setFileBasicHeat(Path path, int heat) {
        try (CommentedFileConfig file = CommentedFileConfig.of(path)) {
            file.load();
            file.set("low_heated.basicBurnerHeat", heat);
            file.save();
        }
    }

    private static byte[] readFileBytes(Path path) {
        try {
            return Files.exists(path) ? Files.readAllBytes(path) : null;
        } catch (IOException exception) {
            throw new RuntimeException(exception);
        }
    }

    private static void writeFileBytes(Path path, byte[] bytes) {
        try {
            if (bytes == null) {
                Files.deleteIfExists(path);
            } else {
                Files.write(path, bytes);
            }
        } catch (IOException exception) {
            throw new RuntimeException(exception);
        }
    }

    private static void awaitConfig(GameTestHelper helper, java.util.function.BooleanSupplier condition,
        String message, int remaining, Runnable restore, Runnable onReady) {
        if (condition.getAsBoolean()) {
            onReady.run();
            return;
        }
        if (remaining <= 0) {
            restore.run();
            helper.assertTrue(false, message);
            return;
        }
        helper.runAfterDelay(2, () -> awaitConfig(helper, condition, message, remaining - 1, restore, onReady));
    }

    private static void runSteps(GameTestHelper helper, List<Step> steps, int index) {
        if (index >= steps.size()) {
            return;
        }
        Step step = steps.get(index);
        helper.runAfterDelay(step.delay, () -> {
            step.action.run();
            runSteps(helper, steps, index + 1);
        });
    }

    private record Step(int delay, Runnable action) {
    }

    private OptionalBurnerGameTests() {
    }
}
