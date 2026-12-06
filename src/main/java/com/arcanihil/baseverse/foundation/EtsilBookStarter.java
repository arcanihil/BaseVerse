package com.arcanihil.baseverse.foundation;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import vazkii.patchouli.api.PatchouliAPI;

/**
 * Grants the Book of Etsil ("Книга Эцила") to players once when they first enter a world.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class EtsilBookStarter {
    private static final ResourceLocation BOOK_ID =
            ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "book_of_etsil");
    private static final String GIVEN_TAG = "baseverse_received_etsil_book";

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (persisted.getBoolean(GIVEN_TAG)) {
            return;
        }
        ItemStack book = PatchouliAPI.get().getBookStack(BOOK_ID);
        if (!book.isEmpty()) {
            if (!player.getInventory().add(book)) {
                player.drop(book, false);
            }
            ItemStack seal = new ItemStack(ModItems.PATH_SEAL.get());
            if (!player.getInventory().add(seal)) {
                player.drop(seal, false);
            }
            persisted.putBoolean(GIVEN_TAG, true);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        }
    }
}
