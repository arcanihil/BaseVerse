package com.arcanihil.baseverse.magic;

import com.arcanihil.baseverse.block.foundation.ModBlockEntities;
import com.arcanihil.baseverse.network.LifeStatsPayloads.EnchantmentOption;
import com.arcanihil.baseverse.network.LifeStatsPayloads.OpenEnchantmentChoicePayload;
import com.arcanihil.baseverse.path.ModAttachments;
import com.arcanihil.baseverse.path.StudyPath;
import com.arcanihil.baseverse.stats.LifeStatsData;
import com.arcanihil.baseverse.stats.LifeStatsManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Comparator;
import java.util.List;

/**
 * Stores an Enchanted Book placed on the Magic Table and tracks will-concentration
 * progress to awaken, train, or mindfully re-enchant books.
 */
public class MagicTableBlockEntity extends BlockEntity {
    public static final int MAX_CONCENTRATION = 36;
    private static final DustColorTransitionOptions ESSENCE_PARTICLE =
            new DustColorTransitionOptions(new Vector3f(0.66F, 0.33F, 0.97F), new Vector3f(0.91F, 0.47F, 0.98F), 1.3F);

    private ItemStack book = ItemStack.EMPTY;
    private int concentration = 0;

    public MagicTableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MAGIC_TABLE.get(), pos, state);
    }

    public ItemStack getBook() {
        return book;
    }

    public int getConcentration() {
        return concentration;
    }

    public void setBook(ItemStack stack) {
        this.book = stack;
        this.concentration = 0;
        sync();
    }

    public ItemStack takeBook() {
        ItemStack removed = this.book.copy();
        this.book = ItemStack.EMPTY;
        this.concentration = 0;
        sync();
        return removed;
    }

    public void concentrate(ServerPlayer player) {
        if (book.isEmpty() || !book.is(Items.ENCHANTED_BOOK) || !(level instanceof ServerLevel serverLevel)) {
            return;
        }

        LifeStatsData current = player.getData(ModAttachments.LIFE_STATS.get());
        if (!current.magic().unlocked() && player.getData(ModAttachments.STUDY_PATH.get()) != StudyPath.MAGICAL) {
            serverLevel.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.35F, 0.85F);
            player.displayClientMessage(Component.translatable("message.baseverse.magic_requires_magical_path"), true);
            return;
        }
        if (current.magic().exhausted()) {
            serverLevel.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.35F, 0.9F);
            player.displayClientMessage(Component.translatable("message.baseverse.magic_exhausted_locked"), true);
            return;
        }

        concentration = Math.min(MAX_CONCENTRATION, concentration + 6);

        double sx = worldPosition.getX() + 0.5;
        double sy = worldPosition.getY() + 1.15;
        double sz = worldPosition.getZ() + 0.5;
        double px = player.getX();
        double py = player.getY() + 1.2;
        double pz = player.getZ();

        for (int i = 0; i < 6; i++) {
            double t = i / 5.0;
            serverLevel.sendParticles(
                    ESSENCE_PARTICLE,
                    sx + (px - sx) * t,
                    sy + (py - sy) * t + Math.sin(t * Math.PI) * 0.25,
                    sz + (pz - sz) * t,
                    1, 0.04, 0.04, 0.04, 0.0
            );
        }
        serverLevel.sendParticles(ParticleTypes.ENCHANT, sx, sy + 0.2, sz, 4, 0.3, 0.25, 0.3, 0.35);

        float pitch = 0.85F + (concentration / (float) MAX_CONCENTRATION) * 0.8F;
        serverLevel.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.75F, pitch);

        if (concentration >= MAX_CONCENTRATION) {
            if (current.magic().unlocked() && current.tree().magicMindful()) {
                sync();
                PacketDistributor.sendToPlayer(player, new OpenEnchantmentChoicePayload(
                        worldPosition,
                        current.magic().level(),
                        buildEnchantmentOptions(serverLevel)
                ));
            } else {
                completeAwakeningOrTraining(player, serverLevel);
            }
        } else {
            sync();
        }
    }

    private void completeAwakeningOrTraining(ServerPlayer player, ServerLevel serverLevel) {
        LifeStatsData current = player.getData(ModAttachments.LIFE_STATS.get());
        boolean wasAwakened = current.magic().unlocked();
        float stripChance = EnchantmentOdds.calculateRandomStripChance(wasAwakened ? current.magic().level() : 1);

        if (serverLevel.random.nextFloat() < stripChance) {
            this.book = new ItemStack(Items.BOOK);
        } else {
            this.book = createRandomEnchantedBook(serverLevel);
        }
        this.concentration = 0;
        sync();

        grantMagicProgress(player, serverLevel, current, wasAwakened);
    }

    public void applyChosenEnchantment(ServerPlayer player, ResourceLocation enchantmentId, int chosenLevel) {
        if (book.isEmpty() || !book.is(Items.ENCHANTED_BOOK) || concentration < MAX_CONCENTRATION || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        LifeStatsData current = player.getData(ModAttachments.LIFE_STATS.get());
        if (!current.magic().unlocked() || !current.tree().magicMindful() || current.magic().exhausted()) {
            return;
        }

        Registry<Enchantment> registry = serverLevel.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        Holder.Reference<Enchantment> chosen = registry.getHolder(enchantmentId).orElse(null);
        if (chosen == null) {
            return;
        }

        int maxLevel = Math.max(1, chosen.value().getMaxLevel());
        int clampedLevel = Math.max(1, Math.min(maxLevel, chosenLevel));
        float stripChance = EnchantmentOdds.calculateChosenStripChance(
                current.magic().level(),
                chosen.value().getWeight(),
                clampedLevel
        );

        if (serverLevel.random.nextFloat() < stripChance) {
            this.book = new ItemStack(Items.BOOK);
            player.displayClientMessage(Component.translatable("message.baseverse.book_enchantment_lost"), true);
        } else {
            this.book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(chosen, clampedLevel));
        }
        this.concentration = 0;
        sync();

        grantMagicProgress(player, serverLevel, current, true);
    }

    private void grantMagicProgress(ServerPlayer player, ServerLevel serverLevel, LifeStatsData current, boolean wasAwakened) {
        int gainedXp = wasAwakened ? current.magic().calculateEarlyMethodXp(35) : 0;
        LifeStatsData.AspectStat updatedMagic = wasAwakened
                ? current.magic().addXp(gainedXp).addExhaustion(25.0F, current.magicMaxExhaustion())
                : current.magic().unlock().addExhaustion(20.0F, current.magicMaxExhaustion());
        LifeStatsData updated = current.withMagic(updatedMagic);
        LifeStatsManager.sync(player, updated);

        if (updatedMagic.exhausted()) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, true, false));
            player.displayClientMessage(Component.translatable("message.baseverse.magic_exhausted_triggered"), true);
        }

        double cx = worldPosition.getX() + 0.5;
        double cy = worldPosition.getY() + 1.2;
        double cz = worldPosition.getZ() + 0.5;
        serverLevel.sendParticles(ESSENCE_PARTICLE, cx, cy, cz, 35, 0.45, 0.45, 0.45, 0.10);
        serverLevel.sendParticles(ParticleTypes.END_ROD, cx, cy, cz, 16, 0.35, 0.35, 0.35, 0.08);

        if (!wasAwakened) {
            serverLevel.playSound(null, worldPosition, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9F, 1.0F);
            player.sendSystemMessage(Component.translatable("message.baseverse.magic_essence_awakened"));
        } else {
            serverLevel.playSound(null, worldPosition, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 0.9F, 1.2F);
            player.sendSystemMessage(Component.translatable("message.baseverse.magic_essence_trained", gainedXp, updatedMagic.level()));
        }
    }

    private List<EnchantmentOption> buildEnchantmentOptions(ServerLevel serverLevel) {
        Registry<Enchantment> registry = serverLevel.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        return registry.holders()
                .map(holder -> new EnchantmentOption(
                        holder.key().location(),
                        holder.value().description(),
                        Math.max(1, holder.value().getMaxLevel()),
                        holder.value().getWeight()
                ))
                .sorted(Comparator.comparing(opt -> opt.name().getString()))
                .toList();
    }

    private ItemStack createRandomEnchantedBook(ServerLevel serverLevel) {
        Registry<Enchantment> registry = serverLevel.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        List<Holder.Reference<Enchantment>> enchantments = registry.holders().toList();
        if (enchantments.isEmpty()) {
            return new ItemStack(Items.BOOK);
        }
        Holder.Reference<Enchantment> chosen = enchantments.get(serverLevel.random.nextInt(enchantments.size()));
        int maxLevel = Math.max(1, chosen.value().getMaxLevel());
        int level = serverLevel.random.nextIntBetweenInclusive(1, maxLevel);
        return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(chosen, level));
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
        if (!book.isEmpty()) {
            tag.put("Book", book.save(registries));
        }
        tag.putInt("Concentration", concentration);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.book = tag.contains("Book") ? ItemStack.parseOptional(registries, tag.getCompound("Book")) : ItemStack.EMPTY;
        this.concentration = tag.getInt("Concentration");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, MagicTableBlockEntity be) {
    }
}
