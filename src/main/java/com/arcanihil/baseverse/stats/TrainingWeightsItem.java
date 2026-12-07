package com.arcanihil.baseverse.stats;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

import java.util.List;

/**
 * Curios training weights worn in bracelet slots to boost Body XP gained from sprinting, jumping, and combat
 * at the cost of a slight movement speed penalty while equipped.
 */
public class TrainingWeightsItem extends Item implements ICurioItem {
    private final float xpBonus;
    private final double speedPenalty;
    private final double attackSpeedPenalty;

    public TrainingWeightsItem(Properties properties, float xpBonus, double speedPenalty, double attackSpeedPenalty) {
        super(properties.stacksTo(1));
        this.xpBonus = xpBonus;
        this.speedPenalty = speedPenalty;
        this.attackSpeedPenalty = attackSpeedPenalty;
    }

    public float getXpBonus() {
        return xpBonus;
    }

    @Override
    public boolean canEquipFromUse(SlotContext slotContext, ItemStack stack) {
        return true;
    }

    @Override
    public Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(
            SlotContext slotContext, ResourceLocation id, ItemStack stack) {
        Multimap<Holder<Attribute>, AttributeModifier> map = LinkedHashMultimap.create();
        map.put(Attributes.MOVEMENT_SPEED,
                new AttributeModifier(id, -Math.abs(speedPenalty), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        map.put(Attributes.ATTACK_SPEED,
                new AttributeModifier(id, -Math.abs(attackSpeedPenalty), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        return map;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int xpPct = Math.round(xpBonus * 100.0F);
        int spdPct = (int) Math.round(Math.abs(speedPenalty) * 100.0);
        int atkPct = (int) Math.round(Math.abs(attackSpeedPenalty) * 100.0);
        tooltip.add(Component.translatable("tooltip.baseverse.weights.xp_bonus", xpPct)
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.baseverse.weights.speed_penalty", spdPct, atkPct)
                .withStyle(ChatFormatting.RED));
        tooltip.add(Component.translatable("tooltip.baseverse.weights.slot_hint")
                .withStyle(ChatFormatting.GRAY));
    }

    /**
     * Returns the total Body XP multiplier from all equipped TrainingWeightsItem curios on the player.
     */
    public static float getBodyXpMultiplier(Player player) {
        return CuriosApi.getCuriosInventory(player)
                .map(inv -> {
                    float bonus = 0.0F;
                    for (SlotResult res : inv.findCurios(stack -> stack.getItem() instanceof TrainingWeightsItem)) {
                        if (res.stack().getItem() instanceof TrainingWeightsItem weights) {
                            bonus += weights.getXpBonus();
                        }
                    }
                    return 1.0F + bonus;
                })
                .orElse(1.0F);
    }
}
