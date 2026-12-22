package com.towerconquest;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class ModeSelectScreen extends Screen {
    private static final Identifier PANEL = new Identifier(TowerConquestMod.MOD_ID, "textures/gui/menu_panel.png");

    public ModeSelectScreen() {
        super(Text.literal("Tower Conquest"));
    }

    @Override
    protected void init() {
        int center = width / 2;
        int top = height / 2 - 4;
        addDrawableChild(ButtonWidget.builder(Text.literal("⚔  PvP — ДУЭЛЬ"), button -> start("duel"))
                .dimensions(center - 112, top, 224, 36).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("♜  КООП — ПРОТИВ ВОЛН"), button -> start("coop"))
                .dimensions(center - 112, top + 46, 224, 36).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), button -> close())
                .dimensions(center - 58, top + 98, 116, 22).build());
    }

    private void start(String mode) {
        TowerConquestClient.sendString(TowerConquestMod.START_MATCH, mode);
        if (client != null) client.setScreen(null);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        context.fill(0, 0, width, height, 0xB908101B);
        int panelTop = height / 4 - 20;
        context.drawTexture(PANEL, width / 2 - 165, panelTop, 0, 0, 330, 260, 256, 256);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("TOWER CONQUEST"), width / 2, panelTop + 28, 0xFFFFD37A);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("ВЫБЕРИ СВОЙ РЕЖИМ"), width / 2, panelTop + 49, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Две башни. Две армии. Одна победа."), width / 2, panelTop + 69, 0xFFB7C7DA);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("PvP — сразись с другом"), width / 2, height / 2 - 31, 0xFFFF9999);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Кооп — отбивай волны вместе"), width / 2, height / 2 + 15, 0xFF9EE7FF);
        super.render(context, mouseX, mouseY, delta);
    }
}
