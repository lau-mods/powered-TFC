package net.claustra01.poweredtfc;

import net.claustra01.poweredtfc.config.PoweredTFCConfig;
import net.claustra01.poweredtfc.registry.PoweredTFCRegistry;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod(PoweredTFC.MOD_ID)
public final class PoweredTFC {
    public static final String MOD_ID = "poweredtfc";

    public PoweredTFC(IEventBus modEventBus, ModContainer modContainer) {
        PoweredTFCRegistry.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.COMMON, PoweredTFCConfig.SPEC);
        modEventBus.addListener(PoweredTFC::commonSetup);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(PoweredTFCRegistry::associateDisplaySources);
    }
}
