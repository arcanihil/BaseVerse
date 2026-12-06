package com.arcanihil.baseverse.client;

import com.arcanihil.baseverse.network.PathPayloads.SelectPathPayload;
import com.arcanihil.baseverse.path.StudyPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * GUI screen allowing the player to choose one of the three Empires/Paths of BaseVerse.
 */
public class PathSelectionScreen extends Screen {
    private static final List<StudyPath> PATHS = List.of(
            StudyPath.MAGICAL,
            StudyPath.TECHNICAL,
            StudyPath.TECHNOMAGICAL
    );

    private final StudyPath currentPath;

    public PathSelectionScreen(StudyPath currentPath) {
        super(Component.translatable("gui.baseverse.path.title"));
        this.currentPath = currentPath;
    }

    @Override
    protected void init() {
        clearWidgets();
        int cardW = 128;
        int gap = 12;
        int totalW = cardW * 3 + gap * 2;
        int startX = (width - totalW) / 2;
        int cardTop = Math.max(42, (height - 170) / 2);

        for (int i = 0; i < PATHS.size(); i++) {
            StudyPath path = PATHS.get(i);
            int cardX = startX + i * (cardW + gap);

            boolean isChosen = currentPath == path;
            boolean canChoose = currentPath == StudyPath.NONE;

            Component btnLabel = isChosen
                    ? Component.translatable("gui.baseverse.path.chosen")
                    : Component.translatable("gui.baseverse.path.choose");

            Button btn = Button.builder(btnLabel, b -> {
                if (canChoose) {
                    PacketDistributor.sendToServer(new SelectPathPayload(path.getOrdinalId()));
                    onClose();
                }
            }).bounds(cardX + 14, cardTop + 132, cardW - 28, 20).build();
            btn.active = canChoose;
            addRenderableWidget(btn);
        }

        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(width / 2 - 50, cardTop + 168, 100, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        graphics.drawCenteredString(font, title, width / 2, 18, 0xFFFFFF);

        int cardW = 128;
        int gap = 12;
        int totalW = cardW * 3 + gap * 2;
        int startX = (width - totalW) / 2;
        int cardTop = Math.max(42, (height - 170) / 2);
        int cardH = 160;

        for (int i = 0; i < PATHS.size(); i++) {
            StudyPath path = PATHS.get(i);
            int x = startX + i * (cardW + gap);
            int borderColor = 0xFF000000 | path.getColor();
            int bgColor = currentPath == path ? 0xD0202028 : 0xB8121218;

            graphics.fill(x, cardTop, x + cardW, cardTop + cardH, bgColor);
            graphics.renderOutline(x, cardTop, cardW, cardH, borderColor);

            graphics.drawCenteredString(font, path.getDisplayName(), x + cardW / 2, cardTop + 10, path.getColor());
            graphics.drawWordWrap(font, path.getEmpireName(), x + 8, cardTop + 26, cardW - 16, 0xFFD8B4FE);
            graphics.drawWordWrap(font, path.getDescription(), x + 8, cardTop + 52, cardW - 16, 0xFFCCCCCC);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
