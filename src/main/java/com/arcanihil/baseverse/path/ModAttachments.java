package com.arcanihil.baseverse.path;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.stats.LifeStatsData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers player data attachments for BaseVerse progression.
 */
public class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, BaseVerseMod.MOD_ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<StudyPath>> STUDY_PATH =
            ATTACHMENT_TYPES.register("study_path", () ->
                    AttachmentType.builder(() -> StudyPath.NONE)
                            .serialize(StudyPath.CODEC)
                            .copyOnDeath()
                            .build()
            );

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<LifeStatsData>> LIFE_STATS =
            ATTACHMENT_TYPES.register("life_stats", () ->
                    AttachmentType.builder(() -> LifeStatsData.DEFAULT)
                            .serialize(LifeStatsData.CODEC)
                            .copyOnDeath()
                            .build()
            );

    public static void register(IEventBus eventBus) {
        ATTACHMENT_TYPES.register(eventBus);
    }
}
