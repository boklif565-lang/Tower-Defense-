package com.towerconquest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public final class TcHud {
    private static int mana = 150;
    private static int wave = 0;
    private static String mode = "none";

    private TcHud() {}

    public static void update(int newMana, int newWave, String newMode) {
        mana = newMana;
        wave = newWave;
        mode = newMode;
    }

    public static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.options.hudHidden) return;

        int x = 8;
        int y = 8;
        context.fill(x, y, x + 178, y + 48, 0xB9111D2B);
        context.fill(x, y, x + 178, y + 2, 0xFFFFC45B);
        context.drawTextWithShadow(client.textRenderer, Text.literal("✦  МАНА  " + mana + " / 500"), x + 9, y + 8, 0xFFFFD37A);
        String label = switch (mode) {
            case "duel" -> "РЕЖИМ: ДУЭЛЬ";
            case "coop" -> "РЕЖИМ: КООП  ·  ВОЛНА " + wave;
            default -> "РЕЖИМ: ОЖИДАНИЕ";
        };
        context.drawTextWithShadow(client.textRenderer, Text.literal(label), x + 9, y + 21, 0xFFE1EAF4);
        context.drawTextWithShadow(client.textRenderer, Text.literal("U — армия     G — режимы"), x + 9, y + 34, 0xFF9FB2C8);
    }
}
