package net.claustra01.poweredtfc.gametest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import net.claustra01.poweredtfc.config.PoweredTFCConfig;
import net.minecraft.gametest.framework.GameTestHelper;

final class ConfigTestSupport {
    private ConfigTestSupport() {
    }

    static Runnable capture(Path configFile) {
        ConfigSnapshot snapshot = snapshotConfig();
        byte[] originalBytes = readFileBytes(configFile);
        return () -> {
            restoreConfig(snapshot);
            writeFileBytes(configFile, originalBytes);
        };
    }

    private record ConfigSnapshot(int smouldering, int fading, int kindled, int seething, int basic,
        int baseAir, double speedMultiplier, int fireHeat, int lavaHeat, double waterCoolingRate,
        int createStress, int tfcStress) {
    }

    private static ConfigSnapshot snapshotConfig() {
        return new ConfigSnapshot(
            PoweredTFCConfig.SMOULDERING_HEAT.get(), PoweredTFCConfig.FADING_HEAT.get(),
            PoweredTFCConfig.KINDLED_HEAT.get(), PoweredTFCConfig.SEETHING_HEAT.get(),
            PoweredTFCConfig.BASIC_BURNER_HEAT.get(), PoweredTFCConfig.BASE_AIR.get(),
            PoweredTFCConfig.SPEED_MULTIPLIER.get(), PoweredTFCConfig.FIRE_HEAT.get(),
            PoweredTFCConfig.LAVA_HEAT.get(), PoweredTFCConfig.WATER_COOLING_RATE.get(),
            PoweredTFCConfig.CREATE_TO_TFC_STRESS_IMPACT.get(),
            PoweredTFCConfig.TFC_TO_CREATE_STRESS_CAPACITY.get());
    }

    private static void restoreConfig(ConfigSnapshot snapshot) {
        PoweredTFCConfig.SMOULDERING_HEAT.set(snapshot.smouldering());
        PoweredTFCConfig.FADING_HEAT.set(snapshot.fading());
        PoweredTFCConfig.KINDLED_HEAT.set(snapshot.kindled());
        PoweredTFCConfig.SEETHING_HEAT.set(snapshot.seething());
        PoweredTFCConfig.BASIC_BURNER_HEAT.set(snapshot.basic());
        PoweredTFCConfig.BASE_AIR.set(snapshot.baseAir());
        PoweredTFCConfig.SPEED_MULTIPLIER.set(snapshot.speedMultiplier());
        PoweredTFCConfig.FIRE_HEAT.set(snapshot.fireHeat());
        PoweredTFCConfig.LAVA_HEAT.set(snapshot.lavaHeat());
        PoweredTFCConfig.WATER_COOLING_RATE.set(snapshot.waterCoolingRate());
        PoweredTFCConfig.CREATE_TO_TFC_STRESS_IMPACT.set(snapshot.createStress());
        PoweredTFCConfig.TFC_TO_CREATE_STRESS_CAPACITY.set(snapshot.tfcStress());
        PoweredTFCConfig.SPEC.afterReload();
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

    static void awaitConfig(GameTestHelper helper, java.util.function.BooleanSupplier condition,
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
        // GameTestServer can finish hundreds of ticks between two real-time file watcher polls.
        try {
            Thread.sleep(50L);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            restore.run();
            throw new IllegalStateException("Interrupted while waiting for config reload", exception);
        }
        helper.runAfterDelay(2, () -> awaitConfig(helper, condition, message, remaining - 1, restore, onReady));
    }
}
