package com.arcanihil.baseverse.magic.high;

import com.arcanihil.baseverse.ModItems;
import com.arcanihil.baseverse.block.foundation.ModBlockEntities;
import com.arcanihil.baseverse.foundation.ModDataComponents;
import com.arcanihil.baseverse.network.HighMagicPayloads.OpenCircleGuiPayload;
import com.arcanihil.baseverse.path.ModAttachments;
import com.arcanihil.baseverse.path.StudyPath;
import com.arcanihil.baseverse.stats.LifeStatsData;
import com.arcanihil.baseverse.stats.LifeStatsManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * Stores High Magic Circle tier (1..4), active item conjuration progress (base 24,000 ticks = 1 day),
 * and stamps created items with Caster's Mark ("Метка Заклинателя").
 */
public class HighMagicCircleBlockEntity extends BlockEntity {
    public static final int BASE_CRAFT_TICKS = 24000;

    private int tier = 1;
    private ItemStack targetItem = ItemStack.EMPTY;
    private ItemStack outputItem = ItemStack.EMPTY;
    private int progress = 0;
    private int totalTime = BASE_CRAFT_TICKS;
    private boolean crafting = false;
    private String casterName = "";

    public HighMagicCircleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HIGH_MAGIC_CIRCLE.get(), pos, state);
    }

    public void initialize(int tier, String casterName) {
        this.tier = Math.max(1, Math.min(4, tier));
        this.casterName = casterName;
        sync();
    }

    public int getTier() {
        return tier;
    }

    public ItemStack getTargetItem() {
        return targetItem;
    }

    public ItemStack getOutputItem() {
        return outputItem;
    }

    public int getProgress() {
        return progress;
    }

    public int getTotalTime() {
        return totalTime;
    }

    public boolean isCrafting() {
        return crafting;
    }

    public void interact(ServerPlayer player) {
        if (!outputItem.isEmpty()) {
            ItemStack taken = outputItem.copy();
            outputItem = ItemStack.EMPTY;
            sync();
            if (!player.getInventory().add(taken)) {
                player.drop(taken, false);
            }
            player.level().playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8F, 1.1F);
            return;
        }

        LifeStatsData stats = player.getData(ModAttachments.LIFE_STATS.get());
        StudyPath path = player.getData(ModAttachments.STUDY_PATH.get());
        if (path != StudyPath.MAGICAL || !stats.magic().unlocked()) {
            player.displayClientMessage(Component.translatable("message.baseverse.high_magic_need_awakened"), true);
            return;
        }

        float speedMult = stats.tree().circleSpeedMultiplier("high");
        int previewTicks = Math.max(200, Math.round(BASE_CRAFT_TICKS * speedMult));
        PacketDistributor.sendToPlayer(player, new OpenCircleGuiPayload(
                worldPosition,
                tier,
                targetItem,
                progress,
                crafting ? totalTime : previewTicks,
                crafting
        ));
    }

    public void startCraft(ServerPlayer player, ResourceLocation itemId) {
        if (crafting || !outputItem.isEmpty() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        LifeStatsData stats = player.getData(ModAttachments.LIFE_STATS.get());
        StudyPath path = player.getData(ModAttachments.STUDY_PATH.get());
        if (path != StudyPath.MAGICAL || !stats.magic().unlocked()) {
            return;
        }

        String requiredTierKey = switch (tier) {
            case 1 -> "ms_high_low_circles";
            case 2 -> "ms_high_scholar_circles";
            case 3 -> "ms_high_core_circles";
            default -> "ms_high_extreme_circles";
        };
        if (stats.tree().magicNodeRank(requiredTierKey) <= 0) {
            player.displayClientMessage(Component.translatable("message.baseverse.circle_need_tier_perk", tier), true);
            return;
        }
        if (!hasHighCatalyst(player)) {
            player.displayClientMessage(Component.translatable("message.baseverse.high_magic_need_catalyst"), true);
            return;
        }
        if (stats.magic().exhausted()) {
            player.displayClientMessage(Component.translatable("message.baseverse.magic_exhausted_locked"), true);
            return;
        }

        HighMagicCircleCatalog.CircleEntry entry = HighMagicCircleCatalog.find(itemId, tier);
        if (entry == null) {
            return;
        }
        if (!stats.hasHeldItem(itemId)) {
            player.displayClientMessage(Component.translatable("message.baseverse.circle_need_held_item"), true);
            return;
        }

        float cost = entry.exhaustionCost() * stats.tree().schoolExhaustionFactor("high");
        LifeStatsData.AspectStat updatedMagic = stats.magic()
                .addXp(25 * tier)
                .addExhaustion(cost, stats.magicMaxExhaustion());
        LifeStatsManager.sync(player, stats.withMagic(updatedMagic));
        if (updatedMagic.exhausted()) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, true, false));
            player.displayClientMessage(Component.translatable("message.baseverse.magic_exhausted_triggered"), true);
        }

        float speedMult = stats.tree().circleSpeedMultiplier("high");
        this.targetItem = entry.createStack();
        this.progress = 0;
        this.totalTime = Math.max(200, Math.round(BASE_CRAFT_TICKS * speedMult));
        this.crafting = true;
        this.casterName = player.getGameProfile().getName();
        sync();

        serverLevel.playSound(null, worldPosition, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 0.9F, 1.0F);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, HighMagicCircleBlockEntity be) {
        if (!be.crafting || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        be.progress++;
        if (be.progress % 20 == 0) {
            serverLevel.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() + 0.5,
                    2, 0.35, 0.2, 0.35, 0.01);
        }

        if (be.progress >= be.totalTime) {
            ItemStack result = be.targetItem.copy();
            String mark = be.casterName.isEmpty() ? "Unknown" : be.casterName;
            result.set(ModDataComponents.CASTER_MARK.get(), mark);
            be.outputItem = result;
            be.targetItem = ItemStack.EMPTY;
            be.progress = 0;
            be.crafting = false;
            be.sync();

            serverLevel.sendParticles(ParticleTypes.FLASH, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
            serverLevel.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8F, 1.2F);
        } else if (be.progress % 40 == 0) {
            be.setChanged();
        }
    }

    private static boolean hasHighCatalyst(ServerPlayer player) {
        if (player.getMainHandItem().is(ModItems.CATALYST_HIGH.get())
                || player.getOffhandItem().is(ModItems.CATALYST_HIGH.get())) {
            return true;
        }
        return CuriosApi.getCuriosInventory(player)
                .map(inv -> inv.findFirstCurio(ModItems.CATALYST_HIGH.get()).isPresent())
                .orElse(false);
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Tier", tier);
        tag.putInt("Progress", progress);
        tag.putInt("TotalTime", totalTime);
        tag.putBoolean("Crafting", crafting);
        tag.putString("CasterName", casterName);
        if (!targetItem.isEmpty()) {
            tag.put("TargetItem", targetItem.save(registries));
        }
        if (!outputItem.isEmpty()) {
            tag.put("OutputItem", outputItem.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.tier = Math.max(1, Math.min(4, tag.getInt("Tier")));
        this.progress = tag.getInt("Progress");
        this.totalTime = Math.max(200, tag.getInt("TotalTime"));
        this.crafting = tag.getBoolean("Crafting");
        this.casterName = tag.getString("CasterName");
        this.targetItem = tag.contains("TargetItem") ? ItemStack.parseOptional(registries, tag.getCompound("TargetItem")) : ItemStack.EMPTY;
        this.outputItem = tag.contains("OutputItem") ? ItemStack.parseOptional(registries, tag.getCompound("OutputItem")) : ItemStack.EMPTY;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
