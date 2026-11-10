package net.claustra01.poweredtfc.registry;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.registry.CreateRegistries;
import net.claustra01.poweredtfc.PoweredTFC;
import net.claustra01.poweredtfc.display.BlastFurnaceDisplaySource;
import net.claustra01.poweredtfc.display.CrucibleDisplaySource;
import net.dries007.tfc.common.blockentities.TFCBlockEntities;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PoweredTFCRegistry {
    private static final DeferredRegister<DisplaySource> DISPLAY_SOURCES =
        DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, PoweredTFC.MOD_ID);

    public static final DeferredHolder<DisplaySource, CrucibleDisplaySource> TFC_CRUCIBLE_DISPLAY_SOURCE =
        DISPLAY_SOURCES.register("tfc_crucible", CrucibleDisplaySource::new);
    public static final DeferredHolder<DisplaySource, BlastFurnaceDisplaySource> TFC_BLAST_FURNACE_DISPLAY_SOURCE =
        DISPLAY_SOURCES.register("tfc_blast_furnace", BlastFurnaceDisplaySource::new);

    public static void register(IEventBus modEventBus) {
        DISPLAY_SOURCES.register(modEventBus);
    }

    public static void associateDisplaySources() {
        DisplaySource.BY_BLOCK_ENTITY.add(TFCBlockEntities.CRUCIBLE.get(), TFC_CRUCIBLE_DISPLAY_SOURCE.get());
        DisplaySource.BY_BLOCK_ENTITY.add(TFCBlockEntities.BLAST_FURNACE.get(),
            TFC_BLAST_FURNACE_DISPLAY_SOURCE.get());
    }

    private PoweredTFCRegistry() {
    }
}
