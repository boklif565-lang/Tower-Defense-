package com.towerconquest;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class ModeSelectScreen extends Screen {
    private static final String[] DIFFICULTIES = {"easy", "normal", "hard", "nightmare"};
    private static final String[] LABELS = {"ЛЁГКАЯ", "НОРМАЛЬНАЯ", "СЛОЖНАЯ", "КОШМАРНАЯ"};
    private static int difficultyIndex = 1;

    public ModeSelectScreen() {
        super(Text.literal("Tower Conquest"));
    }

    @Override
    protected void init() {
        int center = width / 2;
        int top = height / 2 - 12;

        addDrawableChild(ButtonWidget.builder(Text.literal("СЛОЖНОСТЬ: " + LABELS[difficultyIndex] + "  ↻"),
                button -> {
                    difficultyIndex = (difficultyIndex + 1) % DIFFICULTIES.length;
                    clearAndInit();
                }).dimensions(center - 128, top - 45, 256, 28).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("⚔  PvP — ДУЭЛЬ"), button -> start("duel"))
                .dimensions(center - 128, top, 256, 38).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("♜  КООП — ПРОТИВ ВОЛН"), button -> start("coop"))
                .dimensions(center - 128, top + 50, 256, 38).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Продолжить игру"), button -> close())
                .dimensions(center - 80, top + 103, 160, 22).build());
    }

    private void start(String mode) {
        var buffer = PacketByteBufs.create();
        buffer.writeString(mode);
        buffer.writeString(DIFFICULTIES[difficultyIndex]);
        ClientPlayNetworking.send(TowerConquestMod.START_MATCH, buffer);
        if (client != null) client.setScreen(null);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        context.fill(0, 0, width, height, 0xC908101B);
        int left = width / 2 - 185;
        int top = height / 4;
        context.fill(left, top, left + 370, top + 290, 0xE8172638);
        context.fill(left, top, left + 370, top + 4, 0xFFFFC45B);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("TOWER CONQUEST"), width / 2, top + 22, 0xFFFFD37A);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("ВЫБЕРИ РЕЖИМ И СЛОЖНОСТЬ"), width / 2, top + 43, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Разрушь вражескую башню или защити свою."), width / 2, top + 63, 0xFFB7C7DA);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("МАНА: Z · X · C · V — быстрый призыв"), width / 2, top + 242, 0xFFFFD37A);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("G — управление бойцом   U — армия"), width / 2, top + 259, 0xFFB7C7DA);
        super.render(context, mouseX, mouseY, delta);
    }
}