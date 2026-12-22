package com.towerconquest;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class UnitSelectScreen extends Screen {
    private static final String[][] UNITS = {
            {"hrun", "Хрюн IV", "350", "Императорское хрюканье", "80"},
            {"ronin", "Теневой ронин", "70", "Шаг тени", "40"},
            {"golem", "Кристальный голем", "170", "Кристальная броня", "70"},
            {"storm_mage", "Штормовой маг", "120", "Грозовой разряд", "55"},
            {"burrower", "Подкопник", "95", "Подземный рывок", "45"},
            {"rune_knight", "Рунный рыцарь", "115", "Рунический щит", "50"},
            {"chicken_knight", "Курицарь", "65", "Боевой клекот", "30"},
            {"goblin_accountant", "Гоблин-бухгалтер", "85", "Аудит реальности", "35"}
    };

    public UnitSelectScreen() {
        super(Text.literal("Армия"));
    }

    @Override
    protected void init() {
        int cardWidth = Math.min(250, (width - 56) / 2);
        int startX = width / 2 - cardWidth - 8;
        int startY = Math.max(65, height / 2 - 128);
        for (int i = 0; i < UNITS.length; i++) {
            int x = startX + (i % 2) * (cardWidth + 16);
            int y = startY + (i / 2) * 54;
            String id = UNITS[i][0];
            int summonWidth = cardWidth - 122;

            addDrawableChild(ButtonWidget.builder(Text.literal("Призвать · " + UNITS[i][2] + " ✦"),
                    button -> TowerConquestClient.sendString(TowerConquestMod.SUMMON_UNIT, id))
                    .dimensions(x + 42, y + 22, summonWidth, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Навык · " + UNITS[i][4]),
                    button -> TowerConquestClient.sendString(TowerConquestMod.USE_ABILITY, id))
                    .dimensions(x + 46 + summonWidth, y + 22, 76, 20).build());
        }

        addDrawableChild(ButtonWidget.builder(Text.literal("Улучшить генератор маны"),
                button -> ClientPlayNetworking.send(TowerConquestMod.UPGRADE_MANA, PacketByteBufs.create()))
                .dimensions(width / 2 - 128, height - 54, 256, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Готово"), button -> close())
                .dimensions(width / 2 - 48, height - 29, 96, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        context.fill(0, 0, width, height, 0xC908101B);
        context.fill(width / 2 - 275, 16, width / 2 + 275, height - 10, 0xE8172638);
        context.fill(width / 2 - 275, 16, width / 2 + 275, 20, 0xFFFFC45B);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("АРМИЯ TOWER CONQUEST"), width / 2, 30, 0xFFFFD37A);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Призывай бойцов и используй их активные способности."), width / 2, 46, 0xFFB7C7DA);

        int cardWidth = Math.min(250, (width - 56) / 2);
        int startX = width / 2 - cardWidth - 8;
        int startY = Math.max(65, height / 2 - 128);
        for (int i = 0; i < UNITS.length; i++) {
            int x = startX + (i % 2) * (cardWidth + 16);
            int y = startY + (i / 2) * 54;
            context.fill(x, y, x + cardWidth, y + 48, 0xE0263B51);
            Identifier icon = new Identifier(TowerConquestMod.MOD_ID, "textures/gui/units/" + UNITS[i][0] + ".png");
            context.drawTexture(icon, x + 5, y + 7, 0, 0, 32, 32, 32, 32);
            context.drawTextWithShadow(textRenderer, Text.literal(UNITS[i][1]), x + 42, y + 3, 0xFFFFFFFF);
            context.drawTextWithShadow(textRenderer, Text.literal(UNITS[i][3]), x + 42, y + 13, 0xFFB8C6D8);
        }

        String upgrade = TcHud.manaLevel >= 5 ? "Генератор максимального уровня"
                : "Улучшение · " + TcHud.upgradeCost + " маны  |  скорость " + TcHud.manaRate + " → " + (TcHud.manaRate + 2) + "/сек";
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(upgrade), width / 2, height - 70, 0xFFFFD37A);
        super.render(context, mouseX, mouseY, delta);
    }
}