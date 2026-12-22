package com.towerconquest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class TcHud {
    public static int mana = 250;
    public static int manaRate = 4;
    public static int manaLevel = 0;
    public static int upgradeCost = 120;

    private static int wave;
    private static String mode = "none";
    private static String difficulty = "normal";
    private static float redTower = 1000;
    private static float blueTower = 1000;
    private static boolean piloting;

    private static final int TOWER_MAX = 1000;
    private static final String[] QUICK_IDS = {"ronin", "rune_knight", "storm_mage", "hrun"};
    private static final String[] QUICK_NAMES = {"РОНИН", "РЫЦАРЬ", "МАГ", "ХРЮН"};
    private static final String[] QUICK_KEYS = {"Z", "X", "C", "V"};
    private static final String[] QUICK_COST = {"70", "115", "120", "350"};

    private TcHud() {}

    public static void update(int newMana, int newRate, int newLevel, int newUpgradeCost, int newWave,
                              String newMode, String newDifficulty, float newRedTower, float newBlueTower,
                              boolean newPiloting) {
        mana = newMana;
        manaRate = newRate;
        manaLevel = newLevel;
        upgradeCost = newUpgradeCost;
        wave = newWave;
        mode = newMode;
        difficulty = newDifficulty;
        redTower = newRedTower;
        blueTower = newBlueTower;
        piloting = newPiloting;
    }

    public static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.options.hudHidden) return;

        int left = 8;
        int top = 8;
        context.fill(left, top, left + 188, top + 53, 0xC9111D2B);
        context.fill(left, top, left + 188, top + 3, 0xFFFFC45B);
        context.drawTextWithShadow(client.textRenderer, Text.literal("✦ МАНА  " + mana + " / 700"), left + 9, top + 8, 0xFFFFD37A);
        context.drawTextWithShadow(client.textRenderer, Text.literal("+" + manaRate + " маны/сек  ·  генератор " + manaLevel + " ур."), left + 9, top + 21, 0xFFE1EAF4);
        context.drawTextWithShadow(client.textRenderer, Text.literal(modeLabel() + "  ·  " + difficultyLabel()), left + 9, top + 36, 0xFF9FB2C8);

        int right = client.getWindow().getScaledWidth() - 196;
        drawTowerBar(context, client, right, 10, "КРАСНАЯ БАШНЯ", redTower, 0xFFE45D5D);
        drawTowerBar(context, client, right, 33, "СИНЯЯ БАШНЯ", blueTower, 0xFF62A8F5);

        int cardWidth = 56;
        int gap = 5;
        int startX = (client.getWindow().getScaledWidth() - (4 * cardWidth + 3 * gap)) / 2;
        int y = client.getWindow().getScaledHeight() - 53;
        for (int i = 0; i < 4; i++) {
            int x = startX + i * (cardWidth + gap);
            context.fill(x, y, x + cardWidth, y + 45, 0xD9142232);
            context.fill(x, y, x + cardWidth, y + 2, i == 3 ? 0xFFFFD05C : 0xFF6D8CAA);
            Identifier icon = new Identifier(TowerConquestMod.MOD_ID, "textures/gui/units/" + QUICK_IDS[i] + ".png");
            context.drawTexture(icon, x + 3, y + 6, 0, 0, 25, 25, 32, 32);
            context.drawTextWithShadow(client.textRenderer, Text.literal(QUICK_KEYS[i]), x + 34, y + 8, 0xFFFFD37A);
            context.drawCenteredTextWithShadow(client.textRenderer, Text.literal(QUICK_NAMES[i]), x + cardWidth / 2, y + 32, 0xFFFFFFFF);
            context.drawCenteredTextWithShadow(client.textRenderer, Text.literal(QUICK_COST[i] + " ✦"), x + cardWidth / 2, y + 39, 0xFFB7C7DA);
        }

        String controls = piloting ? "G — выйти из бойца" : "G — управление бойцом рядом";
        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal(controls + "   ·   U — армия   ·   M — режимы"),
                client.getWindow().getScaledWidth() / 2, y - 12, 0xFFE4ECF5);
    }

    private static void drawTowerBar(DrawContext context, MinecraftClient client, int x, int y,
                                     String label, float hp, int color) {
        context.fill(x, y, x + 188, y + 20, 0xC9111D2B);
        context.drawTextWithShadow(client.textRenderer,
                Text.literal(label + "  " + (int) Math.max(0, hp) + "/" + TOWER_MAX),
                x + 5, y + 2, 0xFFFFFFFF);
        int width = (int) (178 * Math.max(0, Math.min(1, hp / TOWER_MAX)));
        context.fill(x + 5, y + 13, x + 183, y + 17, 0xFF354454);
        if (width > 0) context.fill(x + 5, y + 13, x + 5 + width, y + 17, color);
    }

    private static String modeLabel() {
        return switch (mode) {
            case "duel" -> "ДУЭЛЬ";
            case "coop" -> "КООП · ВОЛНА " + wave;
            default -> "ОЖИДАНИЕ";
        };
    }

    private static String difficultyLabel() {
        return switch (difficulty) {
            case "easy" -> "ЛЕГКО";
            case "hard" -> "СЛОЖНО";
            case "nightmare" -> "КОШМАР";
            default -> "НОРМАЛЬНО";
        };
    }
}