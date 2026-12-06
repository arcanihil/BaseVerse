package com.arcanihil.baseverse.foundation;

import com.arcanihil.baseverse.BaseVerseMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import vazkii.patchouli.api.PatchouliAPI;

import java.util.ArrayList;
import java.util.List;

/**
 * Gives the Book of Etsil a living presence: occasionally shifts it to another
 * slot in the player's inventory when they are not actively holding or dragging it.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class EtsilBookLivingBehavior {
    private static final ResourceLocation BOOK_ID =
            ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "book_of_etsil");

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // Check roughly once every 8 seconds with a 35% chance to shift
        if (player.tickCount % 160 != 0 || player.getRandom().nextFloat() > 0.35F) {
            return;
        }
        if (!player.containerMenu.getCarried().isEmpty()) {
            return;
        }

        ItemStack bookTemplate = PatchouliAPI.get().getBookStack(BOOK_ID);
        if (bookTemplate.isEmpty()) {
            return;
        }

        Inventory inv = player.getInventory();
        int bookSlot = -1;
        List<Integer> emptySlots = new ArrayList<>();

        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack stack = inv.items.get(i);
            if (stack.isEmpty()) {
                if (i != inv.selected) {
                    emptySlots.add(i);
                }
            } else if (bookSlot == -1 && i != inv.selected && ItemStack.isSameItemSameComponents(stack, bookTemplate)) {
                bookSlot = i;
            }
        }

        if (bookSlot != -1 && !emptySlots.isEmpty()) {
            int targetSlot = emptySlots.get(player.getRandom().nextInt(emptySlots.size()));
            ItemStack moving = inv.items.get(bookSlot);
            inv.items.set(bookSlot, ItemStack.EMPTY);
            inv.items.set(targetSlot, moving);
            inv.setChanged();
            player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.35F, 0.6F);
        }
    }
}
