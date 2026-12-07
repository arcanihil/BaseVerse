package com.arcanihil.baseverse.foundation;

import com.arcanihil.baseverse.BaseVerseMod;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Displays the Foundation ("Основа") attribute in item tooltips.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID, value = Dist.CLIENT)
public class FoundationTooltipHandler {
    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        Foundation foundation = FoundationRegistry.get(event.getItemStack());
        if (foundation != null) {
            event.getToolTip().add(
                    Component.translatable("tooltip.baseverse.foundation", foundation.getDisplayName())
                            .withStyle(ChatFormatting.GRAY)
            );
        }
        String casterMark = event.getItemStack().get(ModDataComponents.CASTER_MARK.get());
        if (casterMark != null && !casterMark.isEmpty()) {
            event.getToolTip().add(
                    Component.translatable("tooltip.baseverse.caster_mark", casterMark)
                            .withColor(0xC084FC)
            );
        }
    }
}
