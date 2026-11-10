package net.claustra01.poweredtfc.client;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import net.claustra01.poweredtfc.PoweredTFC;
import net.dries007.tfc.common.TFCTags;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = PoweredTFC.MOD_ID, value = Dist.CLIENT)
public final class GearboxTooltips {
    @SubscribeEvent
    public static void addPowerTransferTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        String key = AllBlocks.GEARBOX.isIn(stack) || AllItems.VERTICAL_GEARBOX.isIn(stack) ? "create_gearbox"
            : stack.is(TFCTags.Items.GEAR_BOXES) ? "tfc_gear_box" : null;
        if (key != null) {
            event.getToolTip().add(Component.translatable("tooltip." + PoweredTFC.MOD_ID + "." + key)
                .withStyle(ChatFormatting.GRAY));
        }
    }

    private GearboxTooltips() {
    }
}
