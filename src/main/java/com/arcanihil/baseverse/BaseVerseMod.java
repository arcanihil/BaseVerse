package com.arcanihil.baseverse;

import com.arcanihil.baseverse.block.foundation.ModBlockEntities;
import com.arcanihil.baseverse.client.BaseVerseClientConfig;
import com.arcanihil.baseverse.fluid.ModFluids;
import com.arcanihil.baseverse.foundation.ModDataComponents;
import com.arcanihil.baseverse.loot.ModLootModifiers;
import com.arcanihil.baseverse.path.ModAttachments;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

@Mod(BaseVerseMod.MOD_ID)
public class BaseVerseMod {
    public static final String MOD_ID = "baseverse";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BaseVerseMod(IEventBus modEventBus, ModContainer modContainer) {
        ModBlocks.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModFluids.register(modEventBus);
        ModItems.register(modEventBus);
        ModEffects.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        ModLootModifiers.register(modEventBus);
        ModDataComponents.register(modEventBus);
        ModAttachments.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.COMMON, BaseVerseConfig.SPEC);
        if (FMLEnvironment.dist.isClient()) {
            BaseVerseClientConfig.register(modContainer);
        }
        modEventBus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ModGameRules::register);
        LOGGER.info("BaseVerse initialized");
    }
}
