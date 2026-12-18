package net.claustra01.poweredtfc.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import javax.xml.parsers.ParserConfigurationException;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import net.claustra01.poweredtfc.PoweredTFC;
import net.claustra01.poweredtfc.config.PoweredTFCConfig;
import net.dries007.tfc.common.blockentities.CharcoalForgeBlockEntity;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.component.TFCComponents;
import net.dries007.tfc.common.component.food.FoodComponent;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.recipes.HeatingRecipe;
import net.dries007.tfc.common.recipes.outputs.ItemStackProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PoweredTFC.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FanHeatingGameTests {
    private static final float TOLERANCE = 0.5f;
    private static final String CONFIG_DEFAULTS_BATCH = "poweredtfc_fan_config_defaults";
    private static final String CONFIG_LIVE_BATCH = "poweredtfc_fan_config_live";

    @BeforeBatch(batch = CONFIG_DEFAULTS_BATCH)
    public static void configureDefaultsReport(ServerLevel level) throws ParserConfigurationException {
        IntegrationGameTests.configureReport(level);
    }

    @BeforeBatch(batch = CONFIG_LIVE_BATCH)
    public static void configureLiveReport(ServerLevel level) throws ParserConfigurationException {
        IntegrationGameTests.configureReport(level);
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID, timeoutTicks = 400)
    public static void flowingMediaAndFiredMolds(GameTestHelper helper) {
        Level level = helper.getLevel();
        ItemStack mold = stack("tfc:ceramic/ingot_mold");
        helper.assertTrue(HeatCapability.getDefinition(mold) == null && HeatCapability.get(mold) != null,
            "A fired mold provides its own heat capability without a data definition");
        ItemStack hot = mold.copy();
        HeatCapability.setTemperature(hot, 1000);
        FanLine water = placeHorizontalLine(helper, 2, "none", hot);
        FanLine lava = placeHorizontalLine(helper, 5, "none", mold);
        placeFallingFluid(level, water.catalyst(), Fluids.WATER);
        placeFallingFluid(level, lava.catalyst(), Fluids.LAVA);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(level.getFluidState(water.catalyst()).is(Fluids.FLOWING_WATER)
                    && level.getFluidState(lava.catalyst()).is(Fluids.FLOWING_LAVA),
                "Only flowing fluids should intersect these air currents");
            ItemStack cooled = FanTestSupport.depotItem(level, water.target());
            helper.assertTrue(cooled.is(mold.getItem()) && HeatCapability.getTemperature(cooled) < 900,
                "Flowing water must actively cool a fired mold");
            ItemStack heated = FanTestSupport.depotItem(level, lava.target());
            helper.assertTrue(heated.is(mold.getItem()) && HeatCapability.getTemperature(heated) > 0,
                "Flowing lava must heat a fired mold");
        });
        helper.runAfterDelay(300, () -> {
            ItemStack heated = FanTestSupport.depotItem(level, lava.target());
            helper.assertTrue(heated.is(mold.getItem()) && heated.getCount() == 1
                    && HeatCapability.getTemperature(heated) > 0,
                "Flowing lava must protect the mold beyond Create's blasting time");
            helper.succeed();
        });
    }

    private static void placeFallingFluid(Level level, BlockPos pos, FlowingFluid fluid) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            level.setBlockAndUpdate(pos.above().relative(side), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(pos.below().relative(side), Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(pos.below(2), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.above(), fluid.getSource(false).createLegacyBlock());
        level.setBlockAndUpdate(pos, fluid.getFlowing(8, true).createLegacyBlock());
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID)
    public static void excludedCatalystEndsHeating(GameTestHelper helper) {
        Level level = helper.getLevel();
        BlockPos fan = helper.absolutePos(new BlockPos(2, 2, 3));
        FanTestSupport.placeFan(level, fan, Direction.EAST, 64);
        FanTestSupport.placeFire(level, fan.east());
        placeMedium(level, fan.east(2), "soul_fire", true);
        BlockPos target = fan.east(3);
        FanTestSupport.placeDepotItem(level, target, stack("tfc:metal/ingot/wrought_iron"));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(level.getBlockState(fan.east(2)).is(Blocks.SOUL_FIRE)
                    && HeatCapability.getTemperature(FanTestSupport.depotItem(level, target)) == 0,
                "Soul fire must end the previous fire segment");
            level.setBlockAndUpdate(fan.east(2), Blocks.AIR.defaultBlockState());
            helper.runAfterDelay(20, () -> {
                assertHeated(helper, level, "fire", FanTestSupport.depotItem(level, target), 0);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID)
    public static void beltSegmentHeatsControllerInventory(GameTestHelper helper) {
        Level level = helper.getLevel();
        BlockPos start = helper.absolutePos(new BlockPos(2, 4, 3));
        BlockPos end = start.east();
        FanTestSupport.placeFan(level, end.below(2), Direction.UP, 64);
        placeMedium(level, end.below(), "lava", false);
        helper.assertTrue(FanTestSupport.placeBelt(level, start), "Belt controller must be placed");
        BeltBlockEntity controller = (BeltBlockEntity) level.getBlockEntity(start);
        BeltBlockEntity segment = (BeltBlockEntity) level.getBlockEntity(end);
        helper.assertTrue(!segment.isController() && segment.getControllerBE() == controller,
            "Only the non-controller segment should be in the air current");
        TransportedItemStack item = new TransportedItemStack(stack("tfc:metal/ingot/wrought_iron"));
        item.beltPosition = segment.index + 0.5f;
        controller.getInventory().addItem(item);
        helper.runAfterDelay(20, () -> {
            CompoundTag update = controller.getUpdateTag(level.registryAccess());
            CompoundTag saved = controller.saveWithFullMetadata(level.registryAccess());
            for (CompoundTag data : List.of(update, saved)) {
                CompoundTag entry = data.getCompound("Inventory").getList("Items", CompoundTag.TAG_COMPOUND)
                    .getCompound(0);
                ItemStack stack = TransportedItemStack.read(entry, level.registryAccess()).stack;
                assertHeated(helper, level, "lava", stack, 0);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 2300)
    public static void fireAndLavaCaps(GameTestHelper helper) {
        Level level = helper.getLevel();
        FanLine fire = placeHorizontalLine(helper, 1, "fire", stack("tfc:metal/ingot/wrought_iron"));
        FanLine lava = placeHorizontalLine(helper, 4, "lava", stack("tfc:metal/ingot/wrought_iron"));

        helper.runAfterDelay(20, () -> {
            ItemStack fireItem = FanTestSupport.depotItem(level, fire.target());
            ItemStack lavaItem = FanTestSupport.depotItem(level, lava.target());
            float fireTemp = HeatCapability.getTemperature(fireItem);
            float lavaTemp = HeatCapability.getTemperature(lavaItem);
            helper.assertTrue(fireItem.is(stack("tfc:metal/ingot/wrought_iron").getItem())
                    && fireTemp > 0.0f && fireTemp < 400.0f,
                "Fire airflow must heat wrought iron gradually below 400 degrees, got " + fireTemp);
            helper.assertTrue(lavaItem.is(stack("tfc:metal/ingot/wrought_iron").getItem())
                    && lavaTemp > 0.0f && lavaTemp < 1300.0f,
                "Lava airflow must heat wrought iron gradually below 1300 degrees, got " + lavaTemp);
        });
        helper.runAfterDelay(2150, () -> {
            ItemStack fireItem = FanTestSupport.depotItem(level, fire.target());
            ItemStack lavaItem = FanTestSupport.depotItem(level, lava.target());
            float fireTemp = HeatCapability.getTemperature(fireItem);
            float lavaTemp = HeatCapability.getTemperature(lavaItem);
            helper.assertTrue(Math.abs(fireTemp - 400.0f) <= TOLERANCE,
                "Fire airflow must cap wrought iron at 400 degrees, got " + fireTemp);
            helper.assertTrue(Math.abs(lavaTemp - 1300.0f) <= TOLERANCE,
                "Lava airflow must cap wrought iron at 1300 degrees, got " + lavaTemp);
            FanTestSupport.setDepotItem(level, fire.target(), lavaItem);
            level.setBlockAndUpdate(lava.target(), Blocks.AIR.defaultBlockState());
            helper.runAfterDelay(5, () -> {
                ItemStack moved = FanTestSupport.depotItem(level, fire.target());
                float movedTemp = HeatCapability.getTemperature(moved);
                helper.assertTrue(movedTemp > 1000.0f && movedTemp <= 1300.0f + TOLERANCE,
                    "A 1300 degree ingot moved into fire airflow must not be forced down to 400, got "
                        + movedTemp);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 340)
    public static void waterCoolingFloor(GameTestHelper helper) {
        Level level = helper.getLevel();
        ItemStack ingot = stack("tfc:metal/ingot/wrought_iron", 2);
        HeatCapability.setTemperature(ingot, 1000.0f);
        FanLine water = placeHorizontalLine(helper, 2, "water", ingot);
        float[] initial = new float[1];

        helper.runAfterDelay(2, () -> {
            initial[0] = HeatCapability.getTemperature(FanTestSupport.depotItem(level, water.target()));
            helper.assertTrue(initial[0] > 0.0f, "The preheated ingot must start above zero");
        });
        helper.runAfterDelay(7, () -> {
            ItemStack current = FanTestSupport.depotItem(level, water.target());
            float temperature = HeatCapability.getTemperature(current);
            float drop = initial[0] - temperature;
            helper.assertTrue(drop > 0.0f && drop <= 8.0f * 5.0f + 4.0f,
                "Water airflow must cool by at most 8 degrees per tick, dropped " + drop + " in 5 ticks");
            helper.assertTrue(current.is(stack("tfc:metal/ingot/wrought_iron").getItem())
                    && current.getCount() == 2,
                "Water cooling must keep the ingot type and count");
        });
        helper.runAfterDelay(170, () -> {
            ItemStack current = FanTestSupport.depotItem(level, water.target());
            float temperature = HeatCapability.getTemperature(current);
            helper.assertTrue(temperature >= 0.0f && temperature <= 0.01f,
                "Water airflow must stop cooling at zero, got " + temperature);
            helper.assertTrue(current.is(stack("tfc:metal/ingot/wrought_iron").getItem())
                    && current.getCount() == 2,
                "Water cooling must not change the type or count after reaching zero");
            helper.runAfterDelay(15, () -> {
                ItemStack after = FanTestSupport.depotItem(level, water.target());
                float afterTemp = HeatCapability.getTemperature(after);
                helper.assertTrue(afterTemp >= 0.0f && afterTemp <= 0.01f,
                    "Continued water airflow must not cool below zero, got " + afterTemp);
                helper.assertTrue(after.is(stack("tfc:metal/ingot/wrought_iron").getItem())
                        && after.getCount() == 2,
                    "Items must stay unchanged while water airflow continues at zero");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 300)
    public static void solidOutputHeatingRecipes(GameTestHelper helper) {
        Level level = helper.getLevel();
        ItemStack beefInput = stack("tfc:food/beef", 3);
        FoodComponent inputFood = beefInput.get(TFCComponents.FOOD);
        helper.assertTrue(inputFood != null, "Raw beef must carry TFC food data");
        HeatingRecipe beefRecipe = HeatingRecipe.getRecipe(beefInput);
        helper.assertTrue(beefRecipe != null, "TFC must define a heating recipe for raw beef");
        ItemStack expectedBeef = beefRecipe.assembleItem(beefInput.copyWithCount(1));
        FoodComponent expectedFood = expectedBeef.get(TFCComponents.FOOD);
        helper.assertTrue(expectedFood != null, "The cooked beef recipe result must carry food data");

        FanLine fire = placeHorizontalLine(helper, 1, "fire", beefInput);
        ItemStack jug = stack("tfc:ceramic/unfired_jug");
        HeatCapability.setTemperature(jug, 1270.0f);
        FanLine lava = placeHorizontalLine(helper, 4, "lava", jug);

        helper.runAfterDelay(2, () -> {
            ItemStack beef = FanTestSupport.depotItem(level, fire.target());
            float temperature = HeatCapability.getTemperature(beef);
            helper.assertTrue(beef.is(stack("tfc:food/beef").getItem()) && beef.getCount() == 3
                    && temperature < 200.0f,
                "Beef below 200 degrees must not convert, got " + beef + " at " + temperature);
        });
        helper.runAfterDelay(220, () -> {
            ItemStack beef = FanTestSupport.depotItem(level, fire.target());
            helper.assertTrue(beef.is(stack("tfc:food/cooked_beef").getItem()) && beef.getCount() == 3,
                "Beef at 200 degrees or above must become the same count of cooked beef, got " + beef);
            helper.assertTrue(HeatCapability.getTemperature(beef) >= 200.0f,
                "Cooked beef must retain a temperature at or above the recipe temperature");
            FoodComponent cookedFood = beef.get(TFCComponents.FOOD);
            helper.assertTrue(cookedFood != null && expectedFood.getData().equals(cookedFood.getData())
                    && new HashSet<>(expectedFood.getTraits()).equals(new HashSet<>(cookedFood.getTraits())),
                "Cooked beef food data must follow the heating recipe result");
            ItemStack resultJug = FanTestSupport.depotItem(level, lava.target());
            float jugTemp = HeatCapability.getTemperature(resultJug);
            helper.assertTrue(resultJug.is(stack("tfc:ceramic/unfired_jug").getItem())
                    && resultJug.getCount() == 1,
                "Unfired jug requires 1399 degrees and must remain unchanged at a 1300 degree cap");
            helper.assertTrue(jugTemp <= 1300.0f + TOLERANCE && jugTemp > 1299.0f,
                "The unfired jug must only reach the lava cap, got " + jugTemp);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 450)
    public static void fluidOutputKeepsInput(GameTestHelper helper) {
        Level level = helper.getLevel();
        Item testInputItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("tfc:metal/ingot/wrought_iron"));
        ItemStack testProbe = new ItemStack(testInputItem, 2);
        List<HeatingRecipe> originalCache = new ArrayList<>();
        for (RecipeHolder<?> holder : level.getRecipeManager().getRecipes()) {
            if (holder.value() instanceof HeatingRecipe heating) {
                originalCache.add(heating);
            }
        }
        List<HeatingRecipe> modifiedCache = new ArrayList<>(originalCache);
        modifiedCache.removeIf(recipe -> recipe.getIngredient().test(testProbe));
        HeatingRecipe testRecipe = new HeatingRecipe(Ingredient.of(testInputItem),
            ItemStackProvider.of(new ItemStack(Items.DIAMOND, 1)),
            new FluidStack(Fluids.LAVA, 100), 300.0f, false);
        modifiedCache.add(testRecipe);
        HeatingRecipe.CACHE.reload(modifiedCache);
        Runnable restore = () -> HeatingRecipe.CACHE.reload(originalCache);
        try {
            helper.assertTrue(HeatingRecipe.getRecipe(new ItemStack(testInputItem)) == testRecipe,
                "The test TFC heating recipe must be resolved for its input item");
            helper.assertTrue(!testRecipe.assembleFluid(testProbe).isEmpty()
                    && !testRecipe.assembleItem(testProbe).isEmpty(),
                "The test recipe must produce both an item and a fluid");
            ItemStack copperInput = stack("tfc:metal/ingot/copper");
            HeatCapability.setTemperature(copperInput, 1050.0f);
            ItemStack testInput = stack("tfc:metal/ingot/wrought_iron", 2);
            HeatCapability.setTemperature(testInput, 280.0f);
            FanLine copper = placeHorizontalLine(helper, 1, "lava", copperInput);
            FanLine test = placeHorizontalLine(helper, 4, "lava", testInput);
            helper.runAfterDelay(300, () -> {
                restore.run();
                ItemStack copperItem = FanTestSupport.depotItem(level, copper.target());
                float copperTemp = HeatCapability.getTemperature(copperItem);
                helper.assertTrue(copperItem.is(stack("tfc:metal/ingot/copper").getItem())
                        && copperItem.getCount() == 1,
                    "A fluid-output copper recipe must keep the copper ingot and its count");
                helper.assertTrue(copperTemp >= 1080.0f && copperTemp <= 1300.0f + TOLERANCE,
                    "Copper must heat to at least 1080 degrees without disappearing, got " + copperTemp);
                ItemStack testItem = FanTestSupport.depotItem(level, test.target());
                float testTemp = HeatCapability.getTemperature(testItem);
                helper.assertTrue(testItem.is(testInputItem) && testItem.getCount() == 2,
                    "An item+fluid recipe output must keep the input item and count");
                helper.assertTrue(testTemp >= 300.0f && testTemp <= 1300.0f + TOLERANCE,
                    "The test input must heat past its 300 degree recipe without converting, got " + testTemp);
                AABB area = new AABB(copper.target()).inflate(4.0);
                helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(),
                    "Fluid-output recipes must not spawn solid byproducts");
                helper.assertTrue(level.getFluidState(copper.target()).isEmpty()
                        && level.getFluidState(copper.target().above()).isEmpty()
                        && level.getFluidState(test.target()).isEmpty()
                        && level.getFluidState(test.target().above()).isEmpty(),
                    "Fluid-output recipes must not emit fluid outputs into the world");
                helper.succeed();
            });
        } catch (RuntimeException exception) {
            restore.run();
            throw exception;
        }
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 160)
    public static void mediaPlacementsHorizontal(GameTestHelper helper) {
        Level level = helper.getLevel();
        FanLine depot = placeHorizontalLine(helper, 1, "fire", stack("tfc:metal/ingot/wrought_iron"));
        FanLine belt = placeHorizontalLine(helper, 3, "fire", stack("tfc:metal/ingot/wrought_iron"), true);
        FanLine droppedLine = placeHorizontalLine(helper, 5, "fire", stack("tfc:metal/ingot/wrought_iron"));
        level.setBlockAndUpdate(droppedLine.target(), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(droppedLine.target().east(), Blocks.STONE.defaultBlockState());
        ItemEntity[] dropped = new ItemEntity[1];
        resetHorizontalTargets(level, depot, belt, droppedLine, 0.0f, dropped);

        helper.runAfterDelay(15, () -> {
            try {
                assertHeated(helper, level, "fire", FanTestSupport.depotItem(level, depot.target()), 0.0f);
                assertHeated(helper, level, "fire", FanTestSupport.beltItem(level, belt.target()), 0.0f);
                assertHeated(helper, level, "fire", droppedStack(dropped), 0.0f);
            } catch (Throwable failure) {
                throw failure;
            }
            replaceCatalyst(level, depot, belt, droppedLine, "lava", true);
            resetHorizontalTargets(level, depot, belt, droppedLine, 0.0f, dropped);
            helper.runAfterDelay(15, () -> {
                assertHeated(helper, level, "lava", FanTestSupport.depotItem(level, depot.target()), 0.0f);
                assertHeated(helper, level, "lava", FanTestSupport.beltItem(level, belt.target()), 0.0f);
                assertHeated(helper, level, "lava", droppedStack(dropped), 0.0f);
                replaceCatalyst(level, depot, belt, droppedLine, "water", true);
                resetHorizontalTargets(level, depot, belt, droppedLine, 100.0f, dropped);
                helper.runAfterDelay(15, () -> {
                    assertCooled(helper, "water", FanTestSupport.depotItem(level, depot.target()), 100.0f);
                    assertCooled(helper, "water", FanTestSupport.beltItem(level, belt.target()), 100.0f);
                    assertCooled(helper, "water", droppedStack(dropped), 100.0f);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 160)
    public static void mediaPlacementsVertical(GameTestHelper helper) {
        Level level = helper.getLevel();
        FanLine depot = placeVerticalLine(helper, 1, 2, "fire", stack("tfc:metal/ingot/wrought_iron"), false);
        FanLine belt = placeVerticalLine(helper, 3, 4, "fire", stack("tfc:metal/ingot/wrought_iron"), true);
        FanLine droppedLine = placeVerticalLine(helper, 5, 6, "fire", stack("tfc:metal/ingot/wrought_iron"), false);
        level.setBlockAndUpdate(droppedLine.target(), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(droppedLine.target().above(), Blocks.STONE.defaultBlockState());
        ItemEntity[] dropped = new ItemEntity[1];
        resetVerticalTargets(level, depot, belt, droppedLine, 0.0f, dropped);

        helper.runAfterDelay(15, () -> {
            assertHeated(helper, level, "fire", FanTestSupport.depotItem(level, depot.target()), 0.0f);
            assertHeated(helper, level, "fire", FanTestSupport.beltItem(level, belt.target()), 0.0f);
            assertHeated(helper, level, "fire", droppedStack(dropped), 0.0f);
            replaceCatalyst(level, depot, belt, droppedLine, "lava", false);
            resetVerticalTargets(level, depot, belt, droppedLine, 0.0f, dropped);
            helper.runAfterDelay(15, () -> {
                assertHeated(helper, level, "lava", FanTestSupport.depotItem(level, depot.target()), 0.0f);
                assertHeated(helper, level, "lava", FanTestSupport.beltItem(level, belt.target()), 0.0f);
                assertHeated(helper, level, "lava", droppedStack(dropped), 0.0f);
                replaceCatalyst(level, depot, belt, droppedLine, "water", false);
                resetVerticalTargets(level, depot, belt, droppedLine, 100.0f, dropped);
                helper.runAfterDelay(15, () -> {
                    assertCooled(helper, "water", FanTestSupport.depotItem(level, depot.target()), 100.0f);
                    assertCooled(helper, "water", FanTestSupport.beltItem(level, belt.target()), 100.0f);
                    assertCooled(helper, "water", droppedStack(dropped), 100.0f);
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 160)
    public static void airflowRestrictions(GameTestHelper helper) {
        Level level = helper.getLevel();
        FanLine depot = placeBlockedLine(helper, 1, false, new ItemStack(Items.AIR));
        FanLine belt = placeBlockedLine(helper, 3, true, new ItemStack(Items.AIR));
        FanLine droppedLine = placeBlockedLine(helper, 5, false, new ItemStack(Items.AIR));
        level.setBlockAndUpdate(droppedLine.target(), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(droppedLine.target().east(), Blocks.STONE.defaultBlockState());
        ItemStack depotStack = stack("tfc:metal/ingot/wrought_iron");
        FanTestSupport.placeDepotItem(level, depot.target(), depotStack);
        FanTestSupport.setBeltItem(level, belt.target(), stack("tfc:metal/ingot/wrought_iron"));
        ItemEntity[] dropped = new ItemEntity[1];
        ItemEntity entity = new ItemEntity(level, droppedLine.target().getX() + 0.5,
            droppedLine.target().getY() + 0.2, droppedLine.target().getZ() + 0.5,
            stack("tfc:metal/ingot/wrought_iron"));
        entity.setNoGravity(true);
        entity.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(entity);
        dropped[0] = entity;

        helper.runAfterDelay(15, () -> {
            helper.assertTrue(HeatCapability.getTemperature(
                    FanTestSupport.depotItem(level, depot.target())) <= 0.01f,
                "A blocked airflow must not heat a depot beyond the obstruction");
            helper.assertTrue(HeatCapability.getTemperature(
                    FanTestSupport.beltItem(level, belt.target())) <= 0.01f,
                "A blocked airflow must not heat a belt beyond the obstruction");
            helper.assertTrue(HeatCapability.getTemperature(droppedStack(dropped)) <= 0.01f,
                "A blocked airflow must not heat a dropped item beyond the obstruction");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 180)
    public static void normalWindAndStoppedFan(GameTestHelper helper) {
        Level level = helper.getLevel();
        FanLine depot = placeHorizontalLine(helper, 1, "none", stack("tfc:metal/ingot/wrought_iron"));
        FanLine belt = placeHorizontalLine(helper, 3, "none", stack("tfc:metal/ingot/wrought_iron"), true);
        FanLine droppedLine = placeHorizontalLine(helper, 5, "none", stack("tfc:metal/ingot/wrought_iron"));
        level.setBlockAndUpdate(droppedLine.target(), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(droppedLine.target().east(), Blocks.STONE.defaultBlockState());
        ItemEntity[] dropped = new ItemEntity[1];
        resetHorizontalTargets(level, depot, belt, droppedLine, 0.0f, dropped);

        helper.runAfterDelay(20, () -> {
            helper.assertTrue(HeatCapability.getTemperature(
                    FanTestSupport.depotItem(level, depot.target())) <= 0.01f,
                "Normal wind must not apply TFC heating to a depot");
            helper.assertTrue(HeatCapability.getTemperature(
                    FanTestSupport.beltItem(level, belt.target())) <= 0.01f,
                "Normal wind must not apply TFC heating to a belt");
            helper.assertTrue(HeatCapability.getTemperature(droppedStack(dropped)) <= 0.01f,
                "Normal wind must not apply TFC heating to a dropped item");
            FanLine stopped = placeVerticalLine(helper, 6, 3, "lava",
                stack("tfc:metal/ingot/wrought_iron"), false);
            helper.runAfterDelay(25, () -> {
                float beforeStop = HeatCapability.getTemperature(
                    FanTestSupport.depotItem(level, stopped.target()));
                helper.assertTrue(beforeStop > 0.0f, "The vertical lava fan must heat before it stops");
                level.removeBlock(stopped.fan().below(), false);
                helper.runAfterDelay(45, () -> {
                    float afterStop = HeatCapability.getTemperature(
                        FanTestSupport.depotItem(level, stopped.target()));
                    helper.assertTrue(afterStop <= beforeStop + 0.5f,
                        "A stopped fan must stop adding heat, before " + beforeStop + " after " + afterStop);
                    helper.runAfterDelay(10, () -> {
                        float later = HeatCapability.getTemperature(
                            FanTestSupport.depotItem(level, stopped.target()));
                        helper.assertTrue(later <= afterStop + 0.5f,
                            "A stopped fan must not keep heating the item, got " + later);
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 180)
    public static void waterBlockedAndStopped(GameTestHelper helper) {
        Level level = helper.getLevel();
        ItemStack blockedItem = stack("tfc:metal/ingot/wrought_iron");
        HeatCapability.setTemperature(blockedItem, 100.0f);
        FanLine blocked = placeHorizontalLine(helper, 1, "water", blockedItem);
        level.setBlockAndUpdate(blocked.target().east(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(blocked.target(), Blocks.AIR.defaultBlockState());
        helper.assertTrue(FanTestSupport.placeDepotItem(level, blocked.target().east(2),
            blockedItem), "Blocked water target depot must accept an item");

        ItemStack stoppedItem = stack("tfc:metal/ingot/wrought_iron");
        HeatCapability.setTemperature(stoppedItem, 100.0f);
        FanLine stopped = placeHorizontalLine(helper, 4, "water", stoppedItem);
        float[] cooled = new float[1];

        helper.runAfterDelay(10, () -> {
            float blockedTemp = HeatCapability.getTemperature(
                FanTestSupport.depotItem(level, blocked.target().east(2)));
            helper.assertTrue(blockedTemp > 90.0f,
                "A blocked water airflow must not apply fan cooling beyond the obstruction, got "
                    + blockedTemp);
            cooled[0] = HeatCapability.getTemperature(FanTestSupport.depotItem(level, stopped.target()));
            helper.assertTrue(cooled[0] < 100.0f, "Water airflow must cool before the fan is stopped");
            level.removeBlock(stopped.fan().below(), false);
            helper.runAfterDelay(30, () -> {
                float afterStop = HeatCapability.getTemperature(
                    FanTestSupport.depotItem(level, stopped.target()));
                helper.runAfterDelay(10, () -> {
                    float later = HeatCapability.getTemperature(
                        FanTestSupport.depotItem(level, stopped.target()));
                    helper.assertTrue(afterStop - later <= 6.0f,
                        "A stopped water fan must stop additional fan cooling, dropped "
                            + (afterStop - later));
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 120)
    public static void saveReloadPersistsHeat(GameTestHelper helper) {
        Level level = helper.getLevel();
        FanLine fire = placeHorizontalLine(helper, 1, "fire", stack("tfc:metal/ingot/wrought_iron"));
        helper.runAfterDelay(40, () -> {
            ItemStack heated = FanTestSupport.depotItem(level, fire.target());
            float temperature = HeatCapability.getTemperature(heated);
            helper.assertTrue(temperature > 0.0f, "The ingot must heat before save and reload");
            CompoundTag itemTag = (CompoundTag) heated.save(level.registryAccess());
            ItemStack parsed = ItemStack.parse(level.registryAccess(), itemTag).orElseThrow();
            helper.assertTrue(Math.abs(HeatCapability.getTemperature(parsed) - temperature) < 0.01f,
                "A saved item stack must keep its temperature component");

            TransportedItemStack transported = new TransportedItemStack(heated.copy());
            CompoundTag transportedTag = transported.serializeNBT(level.registryAccess());
            TransportedItemStack restoredTransport = TransportedItemStack.read(transportedTag,
                level.registryAccess());
            helper.assertTrue(restoredTransport.stack.is(heated.getItem())
                    && Math.abs(HeatCapability.getTemperature(restoredTransport.stack) - temperature) < 0.01f,
                "A saved belt/depot transport stack must keep its temperature component");

            BlockEntity depot = level.getBlockEntity(fire.target());
            CompoundTag depotTag = depot.saveWithFullMetadata(level.registryAccess());
            BlockPos copyPos = helper.absolutePos(new BlockPos(6, 2, 6));
            level.setBlockAndUpdate(copyPos, com.simibubi.create.AllBlocks.DEPOT.getDefaultState());
            BlockEntity restoredDepot = level.getBlockEntity(copyPos);
            restoredDepot.loadWithComponents(depotTag, level.registryAccess());
            ItemStack restored = FanTestSupport.depotItem(level, copyPos);
            helper.assertTrue(restored.is(heated.getItem())
                    && Math.abs(HeatCapability.getTemperature(restored) - temperature) < 0.01f,
                "A reloaded depot must keep the heated item temperature");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = PoweredTFC.MOD_ID,
        timeoutTicks = 500)
    public static void createProcessingPreserved(GameTestHelper helper) {
        Level level = helper.getLevel();
        SmeltableSample sample = findSmeltableVanillaSample(level);
        helper.assertTrue(sample != null, "A vanilla smelting input without TFC heat must exist");
        FanLine smoking = placeHorizontalLine(helper, 1, "fire", new ItemStack(Items.POTATO));
        FanLine blasting = placeHorizontalLine(helper, 3, "lava", sample.input());
        FanLine washing = placeHorizontalLine(helper, 5, "water", new ItemStack(Items.ICE));
        helper.assertTrue(HeatCapability.getDefinition(new ItemStack(Items.POTATO)) == null
                && HeatCapability.getDefinition(sample.input()) == null
                && HeatCapability.getDefinition(new ItemStack(Items.ICE)) == null,
            "Vanilla processing inputs must not have TFC heat definitions");
        BlockPos forgeFanPos = helper.absolutePos(new BlockPos(2, 2, 6));
        FanTestSupport.placeFan(level, forgeFanPos, Direction.EAST, 64);
        BlockPos forgePos = helper.absolutePos(new BlockPos(3, 2, 6));
        level.setBlockAndUpdate(forgePos, TFCBlocks.CHARCOAL_FORGE.get().defaultBlockState());

        helper.runAfterDelay(2, () -> {
            CharcoalForgeBlockEntity forge = (CharcoalForgeBlockEntity) level.getBlockEntity(forgePos);
            helper.assertTrue(forge != null && forge.getAirTicks() >= 150 && forge.getAirTicks() <= 170,
                "F-002 bellows air supply must remain unchanged");
        });
        helper.runAfterDelay(360, () -> {
            ItemStack smoked = FanTestSupport.depotItem(level, smoking.target());
            ItemStack blasted = FanTestSupport.depotItem(level, blasting.target());
            ItemStack washed = FanTestSupport.depotItem(level, washing.target());
            helper.assertTrue(smoked.is(Items.BAKED_POTATO),
                "Create smoking must still process non-heat items, got " + smoked);
            helper.assertTrue(blasted.is(sample.expectedOutput()),
                "Create blasting must still process non-heat items, got " + blasted);
            helper.assertTrue(washed.is(Items.PACKED_ICE),
                "Create washing must still process non-heat items, got " + washed);
            helper.succeed();
        });
    }

    private record SmeltableSample(ItemStack input, Item expectedOutput) {
    }

    private static SmeltableSample findSmeltableVanillaSample(Level level) {
        for (RecipeHolder<?> holder : level.getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            if (recipe.getType() != RecipeType.SMELTING) {
                continue;
            }
            ItemStack result = recipe.getResultItem(level.registryAccess());
            if (result.isEmpty()) {
                continue;
            }
            for (Ingredient ingredient : recipe.getIngredients()) {
                for (ItemStack candidate : ingredient.getItems()) {
                    if (candidate.isEmpty() || HeatCapability.getDefinition(candidate) != null
                        || result.is(candidate.getItem())) {
                        continue;
                    }
                    if (level.getRecipeManager()
                        .getRecipeFor(RecipeType.SMOKING, new SingleRecipeInput(candidate), level).isPresent()) {
                        continue;
                    }
                    return new SmeltableSample(candidate.copyWithCount(1), result.getItem());
                }
            }
        }
        return null;
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = CONFIG_DEFAULTS_BATCH,
        timeoutTicks = 320)
    public static void fanTemperatureConfigDefaults(GameTestHelper helper) {
        helper.assertTrue(PoweredTFCConfig.FIRE_HEAT.getDefault() == 400
                && PoweredTFCConfig.LAVA_HEAT.getDefault() == 1300
                && PoweredTFCConfig.WATER_COOLING_RATE.getDefault() == 8.0,
            "Fan temperature defaults must be fire 400, lava 1300 and water 8.0");
        var fireSpec = PoweredTFCConfig.FIRE_HEAT.getSpec();
        var lavaSpec = PoweredTFCConfig.LAVA_HEAT.getSpec();
        var waterSpec = PoweredTFCConfig.WATER_COOLING_RATE.getSpec();
        helper.assertTrue(fireSpec.test(0) && fireSpec.test(10000) && !fireSpec.test(-1)
                && !fireSpec.test(10001),
            "fireHeat must be bounded to 0..10000");
        helper.assertTrue(lavaSpec.test(0) && lavaSpec.test(10000) && !lavaSpec.test(-1)
                && !lavaSpec.test(10001),
            "lavaHeat must be bounded to 0..10000");
        helper.assertTrue(waterSpec.test(0.0) && waterSpec.test(10000.0) && !waterSpec.test(-0.1)
                && !waterSpec.test(10000.1),
            "waterCoolingRate must be bounded to 0..10000");

        Path configFile = FMLPaths.CONFIGDIR.get().resolve("poweredtfc-common.toml");
        Runnable restore = ConfigTestSupport.capture(configFile);
        writeOldFanConfig(configFile);
        ConfigTestSupport.awaitConfig(helper, () -> PoweredTFCConfig.SMOULDERING_HEAT.get() == 85
                && PoweredTFCConfig.FADING_HEAT.get() == 1105
                && PoweredTFCConfig.KINDLED_HEAT.get() == 1305
                && PoweredTFCConfig.SEETHING_HEAT.get() == 1805
                && PoweredTFCConfig.BASIC_BURNER_HEAT.get() == 450
                && PoweredTFCConfig.BASE_AIR.get() == 120
                && Math.abs(PoweredTFCConfig.SPEED_MULTIPLIER.get() - 1.5) < 0.001
                && PoweredTFCConfig.CREATE_TO_TFC_STRESS_IMPACT.get() == 33
                && PoweredTFCConfig.TFC_TO_CREATE_STRESS_CAPACITY.get() == 34
                && PoweredTFCConfig.FIRE_HEAT.get() == 400
                && PoweredTFCConfig.LAVA_HEAT.get() == 1300
                && Math.abs(PoweredTFCConfig.WATER_COOLING_RATE.get() - 8.0) < 0.001,
            "An existing config without fan temperature keys must keep its values and receive defaults",
            80, restore, () -> {
                restore.run();
                helper.succeed();
            });
    }

    @GameTest(template = "empty", templateNamespace = "minecraft", batch = CONFIG_LIVE_BATCH,
        timeoutTicks = 900)
    public static void fanTemperatureConfigLiveReload(GameTestHelper helper) {
        Path configFile = FMLPaths.CONFIGDIR.get().resolve("poweredtfc-common.toml");
        Runnable restore = ConfigTestSupport.capture(configFile);
        setFanConfig(400, 1300, 8.0);
        Level level = helper.getLevel();
        FanLine fire = placeHorizontalLine(helper, 1, "fire", stack("tfc:metal/ingot/wrought_iron"));
        FanLine lava = placeHorizontalLine(helper, 3, "lava", stack("tfc:metal/ingot/wrought_iron"));
        ItemStack waterStack = stack("tfc:metal/ingot/wrought_iron");
        HeatCapability.setTemperature(waterStack, 100.0f);
        FanLine water = placeHorizontalLine(helper, 5, "water", waterStack);
        helper.assertTrue(FanTestSupport.placeDepotItem(level, water.target().below(),
            new ItemStack(Items.ICE)), "Water line must accept a washing sample below the path");

        BlockPos forgeFanPos = helper.absolutePos(new BlockPos(2, 2, 6));
        FanTestSupport.placeFan(level, forgeFanPos, Direction.EAST, 64);
        BlockPos forgePos = helper.absolutePos(new BlockPos(3, 2, 6));
        level.setBlockAndUpdate(forgePos, TFCBlocks.CHARCOAL_FORGE.get().defaultBlockState());
        BlockPos burnerPos = helper.absolutePos(new BlockPos(6, 2, 2));
        BlockPos cruciblePos = burnerPos.above();
        level.setBlockAndUpdate(burnerPos, com.simibubi.create.AllBlocks.BLAZE_BURNER.getDefaultState()
            .setValue(com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HEAT_LEVEL,
                com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel.KINDLED));
        level.setBlockAndUpdate(cruciblePos, TFCBlocks.CRUCIBLE.get().defaultBlockState());
        setBurnerStage(level, burnerPos,
            com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel.KINDLED);

        helper.runAfterDelay(2, () -> {
            CharcoalForgeBlockEntity forge = (CharcoalForgeBlockEntity) level.getBlockEntity(forgePos);
            helper.assertTrue(forge != null && forge.getAirTicks() >= 150 && forge.getAirTicks() <= 170,
                "F-002 air supply must remain unchanged by fan heat settings");
            var heat = level.getCapability(net.dries007.tfc.common.capabilities.BlockCapabilities.HEAT,
                cruciblePos, Direction.DOWN);
            helper.assertTrue(heat != null && Math.abs(heat.getTemperature() - 1300.0f) <= 1.5f,
                "Blaze Burner heat supply must remain unchanged by fan heat settings");
        });
        helper.runAfterDelay(30, () -> {
            ItemStack fireItem = stack("tfc:metal/ingot/wrought_iron");
            HeatCapability.setTemperature(fireItem, 390.0f);
            FanTestSupport.setDepotItem(level, fire.target(), fireItem);
            ItemStack lavaItem = stack("tfc:metal/ingot/wrought_iron");
            HeatCapability.setTemperature(lavaItem, 1290.0f);
            FanTestSupport.setDepotItem(level, lava.target(), lavaItem);
            ItemStack waterItem = stack("tfc:metal/ingot/wrought_iron");
            HeatCapability.setTemperature(waterItem, 100.0f);
            FanTestSupport.setDepotItem(level, water.target(), waterItem);
        });
        helper.runAfterDelay(60, () -> {
            try {
                float fireTemp = HeatCapability.getTemperature(FanTestSupport.depotItem(level, fire.target()));
                float lavaTemp = HeatCapability.getTemperature(FanTestSupport.depotItem(level, lava.target()));
                helper.assertTrue(Math.abs(fireTemp - 400.0f) <= TOLERANCE,
                    "Default fireHeat must cap at 400, got " + fireTemp);
                helper.assertTrue(Math.abs(lavaTemp - 1300.0f) <= TOLERANCE,
                    "Default lavaHeat must cap at 1300, got " + lavaTemp);
            } catch (Throwable failure) {
                restore.run();
                throw failure;
            }
            writeAndAwait(helper, configFile, 300, 1200, 4.0, restore, () -> {
                resetSamples(level, fire.target(), lava.target(), water.target(), 290.0f, 1190.0f, 150.0f);
                helper.runAfterDelay(5, () -> {
                    try {
                        float waterTemp = HeatCapability.getTemperature(
                            FanTestSupport.depotItem(level, water.target()));
                        helper.assertTrue(waterTemp < 150.0f && waterTemp > 0.0f
                                && 150.0f - waterTemp <= 4.0f * 7.0f + 2.0f,
                            "Reloaded waterCoolingRate 4 must cool at most 4 per tick, got " + waterTemp);
                        float fireTemp = HeatCapability.getTemperature(
                            FanTestSupport.depotItem(level, fire.target()));
                        helper.assertTrue(fireTemp > 290.0f && fireTemp < 300.0f,
                            "Reloaded fireHeat 300 must heat gradually below 300, got " + fireTemp);
                    } catch (Throwable failure) {
                        restore.run();
                        throw failure;
                    }
                    helper.runAfterDelay(40, () -> {
                        try {
                            float fireTemp = HeatCapability.getTemperature(
                                FanTestSupport.depotItem(level, fire.target()));
                            float lavaTemp = HeatCapability.getTemperature(
                                FanTestSupport.depotItem(level, lava.target()));
                            float waterTemp = HeatCapability.getTemperature(
                                FanTestSupport.depotItem(level, water.target()));
                            helper.assertTrue(Math.abs(fireTemp - 300.0f) <= TOLERANCE,
                                "Reloaded fireHeat must cap at 300, got " + fireTemp);
                            helper.assertTrue(Math.abs(lavaTemp - 1200.0f) <= TOLERANCE,
                                "Reloaded lavaHeat must cap at 1200, got " + lavaTemp);
                            helper.assertTrue(waterTemp <= 0.01f,
                                "Reloaded waterCoolingRate must still cool to zero, got " + waterTemp);
                        } catch (Throwable failure) {
                            restore.run();
                            throw failure;
                        }
                        writeAndAwait(helper, configFile, 0, 1200, 4.0, restore,
                            () -> afterZeroFire(helper, level, configFile, fire, lava, water, restore));
                    });
                });
            });
        });
    }

    private static void afterZeroFire(GameTestHelper helper, Level level, Path configFile, FanLine fire,
        FanLine lava, FanLine water, Runnable restore) {
        resetSamples(level, fire.target(), lava.target(), water.target(), 0.0f, 1190.0f, 100.0f);
        helper.runAfterDelay(12, () -> {
            try {
                float fireTemp = HeatCapability.getTemperature(FanTestSupport.depotItem(level, fire.target()));
                float lavaTemp = HeatCapability.getTemperature(FanTestSupport.depotItem(level, lava.target()));
                float waterTemp = HeatCapability.getTemperature(FanTestSupport.depotItem(level, water.target()));
                helper.assertTrue(fireTemp <= 0.01f,
                    "Zero fireHeat must stop fire heating, got " + fireTemp);
                helper.assertTrue(lavaTemp > 1190.0f,
                    "Lava heating must stay active when fireHeat is zero, got " + lavaTemp);
                helper.assertTrue(waterTemp > 0.0f && waterTemp < 99.0f,
                    "Water cooling must stay active when fireHeat is zero, got " + waterTemp);
            } catch (Throwable failure) {
                restore.run();
                throw failure;
            }
            writeAndAwait(helper, configFile, 300, 0, 4.0, restore,
                () -> afterZeroLava(helper, level, configFile, fire, lava, water, restore));
        });
    }

    private static void afterZeroLava(GameTestHelper helper, Level level, Path configFile, FanLine fire,
        FanLine lava, FanLine water, Runnable restore) {
        resetSamples(level, fire.target(), lava.target(), water.target(), 290.0f, 0.0f, 100.0f);
        helper.runAfterDelay(12, () -> {
            try {
                float fireTemp = HeatCapability.getTemperature(FanTestSupport.depotItem(level, fire.target()));
                float lavaTemp = HeatCapability.getTemperature(FanTestSupport.depotItem(level, lava.target()));
                float waterTemp = HeatCapability.getTemperature(FanTestSupport.depotItem(level, water.target()));
                helper.assertTrue(lavaTemp <= 0.01f,
                    "Zero lavaHeat must stop lava heating, got " + lavaTemp);
                helper.assertTrue(fireTemp > 290.0f,
                    "Fire heating must stay active when lavaHeat is zero, got " + fireTemp);
                helper.assertTrue(waterTemp > 0.0f && waterTemp < 99.0f,
                    "Water cooling must stay active when lavaHeat is zero, got " + waterTemp);
            } catch (Throwable failure) {
                restore.run();
                throw failure;
            }
            writeAndAwait(helper, configFile, 300, 1200, 0.0, restore,
                () -> afterZeroWater(helper, level, fire, lava, water, restore));
        });
    }

    private static void afterZeroWater(GameTestHelper helper, Level level, FanLine fire, FanLine lava,
        FanLine water, Runnable restore) {
        resetSamples(level, fire.target(), lava.target(), water.target(), 290.0f, 1190.0f, 100.0f);
        FanTestSupport.setDepotItem(level, water.target().below(), new ItemStack(Items.ICE));
        helper.runAfterDelay(12, () -> {
            try {
                float fireTemp = HeatCapability.getTemperature(FanTestSupport.depotItem(level, fire.target()));
                float lavaTemp = HeatCapability.getTemperature(FanTestSupport.depotItem(level, lava.target()));
                float waterTemp = HeatCapability.getTemperature(FanTestSupport.depotItem(level, water.target()));
                helper.assertTrue(waterTemp > 90.0f,
                    "Zero waterCoolingRate must stop fan water cooling, got " + waterTemp);
                helper.assertTrue(fireTemp > 290.0f && lavaTemp > 1190.0f,
                    "Fire and lava heating must stay active when water is zero");
            } catch (Throwable failure) {
                restore.run();
                throw failure;
            }
            helper.runAfterDelay(360, () -> {
                try {
                    ItemStack washed = FanTestSupport.depotItem(level, water.target().below());
                    helper.assertTrue(washed.is(Items.PACKED_ICE),
                        "Create washing must still work when waterCoolingRate is zero, got " + washed);
                    CharcoalForgeBlockEntity forge = (CharcoalForgeBlockEntity) level.getBlockEntity(
                        helper.absolutePos(new BlockPos(3, 2, 6)));
                    helper.assertTrue(forge != null && forge.getAirTicks() > 0,
                        "F-002 air supply must keep running after config reloads");
                    var heat = level.getCapability(
                        net.dries007.tfc.common.capabilities.BlockCapabilities.HEAT,
                        helper.absolutePos(new BlockPos(6, 3, 2)), Direction.DOWN);
                    helper.assertTrue(heat != null && Math.abs(heat.getTemperature() - 1300.0f) <= 1.5f,
                        "Blaze Burner heat supply must keep running after config reloads");
                } catch (Throwable failure) {
                    restore.run();
                    throw failure;
                }
                restore.run();
                helper.succeed();
            });
        });
    }

    private static void writeAndAwait(GameTestHelper helper, Path file, int fire, int lava, double water,
        Runnable restore, Runnable then) {
        writeFanTemps(file, fire, lava, water);
        ConfigTestSupport.awaitConfig(helper, () -> PoweredTFCConfig.FIRE_HEAT.get() == fire
                && PoweredTFCConfig.LAVA_HEAT.get() == lava
                && Math.abs(PoweredTFCConfig.WATER_COOLING_RATE.get() - water) < 0.001,
            "Reloading the config file must apply " + fire + "/" + lava + "/" + water, 80, restore, then);
    }

    private record FanLine(BlockPos fan, BlockPos catalyst, BlockPos target) {
    }

    private static FanLine placeHorizontalLine(GameTestHelper helper, int z, String medium, ItemStack targetStack) {
        return placeHorizontalLine(helper, z, medium, targetStack, false);
    }

    private static FanLine placeHorizontalLine(GameTestHelper helper, int z, String medium, ItemStack targetStack,
        boolean belt) {
        Level level = helper.getLevel();
        BlockPos fanPos = helper.absolutePos(new BlockPos(2, 2, z));
        BlockPos catalystPos = helper.absolutePos(new BlockPos(3, 2, z));
        BlockPos targetPos = helper.absolutePos(new BlockPos(4, 2, z));
        helper.assertTrue(FanTestSupport.placeFan(level, fanPos, Direction.EAST, 64) != null,
            "The horizontal fan must be placed");
        placeMedium(level, catalystPos, medium, true);
        boolean placed = belt
            ? FanTestSupport.placeBelt(level, targetPos)
            : FanTestSupport.placeDepotItem(level, targetPos, targetStack);
        helper.assertTrue(placed, "The target block must accept the item for " + medium);
        return new FanLine(fanPos, catalystPos, targetPos);
    }

    private static FanLine placeBlockedLine(GameTestHelper helper, int z, boolean belt, ItemStack ignored) {
        Level level = helper.getLevel();
        BlockPos fanPos = helper.absolutePos(new BlockPos(2, 2, z));
        BlockPos catalystPos = helper.absolutePos(new BlockPos(3, 2, z));
        BlockPos blockerPos = helper.absolutePos(new BlockPos(4, 2, z));
        BlockPos targetPos = helper.absolutePos(new BlockPos(5, 2, z));
        helper.assertTrue(FanTestSupport.placeFan(level, fanPos, Direction.EAST, 64) != null,
            "The blocked horizontal fan must be placed");
        placeMedium(level, catalystPos, "fire", true);
        level.setBlockAndUpdate(blockerPos, Blocks.STONE.defaultBlockState());
        if (belt) {
            helper.assertTrue(FanTestSupport.placeBelt(level, targetPos),
                "The blocked belt must be placed");
        }
        return new FanLine(fanPos, catalystPos, targetPos);
    }

    private static FanLine placeVerticalLine(GameTestHelper helper, int x, int z, String medium,
        ItemStack targetStack, boolean belt) {
        Level level = helper.getLevel();
        BlockPos fanPos = helper.absolutePos(new BlockPos(x, 2, z));
        BlockPos catalystPos = helper.absolutePos(new BlockPos(x, 3, z));
        BlockPos targetPos = helper.absolutePos(new BlockPos(x, 4, z));
        helper.assertTrue(FanTestSupport.placeFan(level, fanPos, Direction.UP, 64) != null,
            "The vertical fan must be placed");
        placeMedium(level, catalystPos, medium, false);
        boolean placed = belt
            ? FanTestSupport.placeBelt(level, targetPos)
            : FanTestSupport.placeDepotItem(level, targetPos, targetStack);
        helper.assertTrue(placed, "The vertical target must accept the item for " + medium);
        return new FanLine(fanPos, catalystPos, targetPos);
    }

    private static void placeMedium(Level level, BlockPos pos, String medium, boolean horizontal) {
        switch (medium) {
            case "fire" -> {
                if (horizontal) {
                    FanTestSupport.placeFire(level, pos);
                } else {
                    level.setBlockAndUpdate(pos, Blocks.FIRE.defaultBlockState());
                }
            }
            case "lava" -> {
                FanTestSupport.placeLava(level, pos);
                containFluid(level, pos, horizontal);
            }
            case "water" -> {
                FanTestSupport.placeWater(level, pos);
                containFluid(level, pos, horizontal);
            }
            case "soul_fire" -> {
                level.setBlockAndUpdate(pos.below(), Blocks.SOUL_SAND.defaultBlockState());
                level.setBlockAndUpdate(pos, Blocks.SOUL_FIRE.defaultBlockState());
            }
            default -> {
            }
        }
    }

    private static void containFluid(Level level, BlockPos pos, boolean horizontal) {
        level.setBlockAndUpdate(pos.north(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.south(), Blocks.STONE.defaultBlockState());
        if (horizontal) {
            level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        } else {
            level.setBlockAndUpdate(pos.east(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(pos.west(), Blocks.STONE.defaultBlockState());
        }
    }

    private static void replaceCatalyst(Level level, FanLine depot, FanLine belt, FanLine dropped,
        String medium, boolean horizontal) {
        placeMedium(level, depot.catalyst(), medium, horizontal);
        placeMedium(level, belt.catalyst(), medium, horizontal);
        placeMedium(level, dropped.catalyst(), medium, horizontal);
    }

    private static void resetHorizontalTargets(Level level, FanLine depot, FanLine belt, FanLine dropped,
        float temperature, ItemEntity[] holder) {
        ItemStack depotStack = stack("tfc:metal/ingot/wrought_iron");
        if (temperature > 0.0f) {
            HeatCapability.setTemperature(depotStack, temperature);
        }
        FanTestSupport.setDepotItem(level, depot.target(), depotStack);
        ItemStack beltStack = stack("tfc:metal/ingot/wrought_iron");
        if (temperature > 0.0f) {
            HeatCapability.setTemperature(beltStack, temperature);
        }
        FanTestSupport.setBeltItem(level, belt.target(), beltStack);
        if (holder[0] != null) {
            holder[0].discard();
        }
        ItemStack droppedStack = stack("tfc:metal/ingot/wrought_iron");
        if (temperature > 0.0f) {
            HeatCapability.setTemperature(droppedStack, temperature);
        }
        ItemEntity entity = new ItemEntity(level, dropped.target().getX() + 0.5,
            dropped.target().getY() + 0.2, dropped.target().getZ() + 0.5, droppedStack);
        entity.setNoGravity(true);
        entity.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(entity);
        holder[0] = entity;
    }

    private static void resetVerticalTargets(Level level, FanLine depot, FanLine belt, FanLine dropped,
        float temperature, ItemEntity[] holder) {
        ItemStack depotStack = stack("tfc:metal/ingot/wrought_iron");
        if (temperature > 0.0f) {
            HeatCapability.setTemperature(depotStack, temperature);
        }
        FanTestSupport.setDepotItem(level, depot.target(), depotStack);
        ItemStack beltStack = stack("tfc:metal/ingot/wrought_iron");
        if (temperature > 0.0f) {
            HeatCapability.setTemperature(beltStack, temperature);
        }
        FanTestSupport.setBeltItem(level, belt.target(), beltStack);
        if (holder[0] != null) {
            holder[0].discard();
        }
        ItemStack droppedStack = stack("tfc:metal/ingot/wrought_iron");
        if (temperature > 0.0f) {
            HeatCapability.setTemperature(droppedStack, temperature);
        }
        ItemEntity entity = new ItemEntity(level, dropped.target().getX() + 0.5,
            dropped.target().getY() + 0.2, dropped.target().getZ() + 0.5, droppedStack);
        entity.setNoGravity(true);
        entity.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(entity);
        holder[0] = entity;
    }

    private static ItemStack droppedStack(ItemEntity[] holder) {
        return holder[0] == null || !holder[0].isAlive() ? ItemStack.EMPTY : holder[0].getItem().copy();
    }

    private static void assertHeated(GameTestHelper helper, Level level, String medium, ItemStack itemStack,
        float initial) {
        float temperature = HeatCapability.getTemperature(itemStack);
        helper.assertTrue(itemStack.is(stack("tfc:metal/ingot/wrought_iron").getItem())
                && temperature > initial && temperature < capFor(medium),
            medium + " airflow must heat the item above " + initial + " below its cap, got " + temperature);
    }

    private static void assertCooled(GameTestHelper helper, String medium, ItemStack itemStack, float initial) {
        float temperature = HeatCapability.getTemperature(itemStack);
        helper.assertTrue(itemStack.is(stack("tfc:metal/ingot/wrought_iron").getItem())
                && temperature >= 0.0f && temperature < initial && temperature < capFor(medium),
            medium + " airflow must cool the item below " + initial + ", got " + temperature);
    }

    private static float capFor(String medium) {
        return switch (medium) {
            case "fire" -> 400.0f;
            case "lava" -> 1300.0f;
            default -> Float.MAX_VALUE;
        };
    }

    private static void resetSamples(Level level, BlockPos fire, BlockPos lava, BlockPos water, float fireTemp,
        float lavaTemp, float waterTemp) {
        ItemStack fireStack = stack("tfc:metal/ingot/wrought_iron");
        if (fireTemp > 0.0f) {
            HeatCapability.setTemperature(fireStack, fireTemp);
        }
        FanTestSupport.setDepotItem(level, fire, fireStack);
        ItemStack lavaStack = stack("tfc:metal/ingot/wrought_iron");
        if (lavaTemp > 0.0f) {
            HeatCapability.setTemperature(lavaStack, lavaTemp);
        }
        FanTestSupport.setDepotItem(level, lava, lavaStack);
        ItemStack waterStack = stack("tfc:metal/ingot/wrought_iron");
        if (waterTemp > 0.0f) {
            HeatCapability.setTemperature(waterStack, waterTemp);
        }
        FanTestSupport.setDepotItem(level, water, waterStack);
    }

    private static void setBurnerStage(Level level, BlockPos pos,
        com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel heatLevel) {
        com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity burner =
            (com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity) level.getBlockEntity(pos);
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
        burner.loadWithComponents(fuel, level.registryAccess());
        burner.updateBlockState();
    }

    private static ItemStack stack(String id) {
        return stack(id, 1);
    }

    private static ItemStack stack(String id, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), count);
    }

    private static void setFanConfig(int fire, int lava, double water) {
        PoweredTFCConfig.FIRE_HEAT.set(fire);
        PoweredTFCConfig.LAVA_HEAT.set(lava);
        PoweredTFCConfig.WATER_COOLING_RATE.set(water);
        PoweredTFCConfig.SPEC.afterReload();
    }

    private static void writeOldFanConfig(Path path) {
        try {
            Files.writeString(path, """
                [blaze_burner]
                smoulderingHeat = 85
                fadingHeat = 1105
                kindledHeat = 1305
                seethingHeat = 1805

                [low_heated]
                basicBurnerHeat = 450

                [encased_fan]
                baseAir = 120
                speedMultiplier = 1.5

                [mechanical_converters]
                createToTfcStressImpact = 33
                tfcToCreateStressCapacity = 34
                """);
        } catch (IOException exception) {
            throw new RuntimeException(exception);
        }
    }

    private static void writeFanTemps(Path path, int fire, int lava, double water) {
        try (CommentedFileConfig file = CommentedFileConfig.of(path)) {
            file.load();
            file.set("encased_fan.fireHeat", fire);
            file.set("encased_fan.lavaHeat", lava);
            file.set("encased_fan.waterCoolingRate", water);
            file.save();
        }
    }

    private FanHeatingGameTests() {
    }
}
