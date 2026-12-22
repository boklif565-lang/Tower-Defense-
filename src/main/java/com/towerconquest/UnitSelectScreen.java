package com.towerconquest;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class UnitSelectScreen extends Screen {
    private static final Identifier PANEL = new Identifier(TowerConquestMod.MOD_ID, "textures/gui/menu_panel.png");
    private static final String[][] UNITS = {
            {"hrun", "Хрюн IV", "350", "Император свиней"},
            {"ronin", "Теневой ронин", "70", "Быстрый боец"},
            {"golem", "Кристальный голем", "160", "Тяжёлая защита"},
            {"storm_mage", "Штормовой маг", "120", "Магия молний"},
            {"burrower", "Подкопник", "90", "Скрытая атака"},
            {"rune_knight", "Рунный рыцарь", "110", "Рунический щит"},
            {"chicken_knight", "Курицарь", "60", "Кудах-тактика"},
            {"goblin_accountant", "Гоблин-бухгалтер", "80", "Сводит врагам баланс"}
    };

    public UnitSelectScreen() {
        super(Text.literal("Армия"));
    }

    @Override
    protected void init() {
        int cardWidth = Math.min(250, (width - 56) / 2);
        int startX = width / 2 - cardWidth - 8;
        int startY = Math.max(58, height / 2 - 112);
        for (int i = 0; i < UNITS.length; i++) {
            int column = i % 2;
            int row = i / 2;
            int x = startX + column * (cardWidth + 16);
            int y = startY + row * 52;
            String id = UNITS[i][0];
            int summonWidth = cardWidth - 118;
            addDrawableChild(ButtonWidget.builder(Text.literal("Призвать · " + UNITS[i][2] + " ✦"),
                    button -> TowerConquestClient.sendString(TowerConquestMod.SUMMON_UNIT, id))
                    .dimensions(x + 42, y + 21, summonWidth, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Навык"),
                    button -> TowerConquestClient.sendString(TowerConquestMod.USE_ABILITY, id))
                    .dimensions(x + 46 + summonWidth, y + 21, 72, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Готово"), button -> close())
                .dimensions(width / 2 - 48, height - 28, 96, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        context.fill(0, 0, width, height, 0xB908101B);
        context.drawTexture(PANEL, width / 2 - 270, 18, 0, 0, 540, height - 30, 256, 256);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("АРМИЯ TOWER CONQUEST"), width / 2, 31, 0xFFFFD37A);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("Призывай бойцов за ману. Навык каждого юнита стоит отдельно."), width / 2, 46, 0xFFB7C7DA);

        int cardWidth = Math.min(250, (width - 56) / 2);
        int startX = width / 2 - cardWidth - 8;
        int startY = Math.max(58, height / 2 - 112);
        for (int i = 0; i < UNITS.length; i++) {
            int x = startX + (i % 2) * (cardWidth + 16);
            int y = startY + (i / 2) * 52;
            context.fill(x, y, x + cardWidth, y + 46, 0xD9263B51);
            Identifier icon = new Identifier(TowerConquestMod.MOD_ID, "textures/gui/units/" + UNITS[i][0] + ".png");
            context.drawTexture(icon, x + 5, y + 6, 0, 0, 32, 32, 32, 32);
            context.drawTextWithShadow(textRenderer, Text.literal(UNITS[i][1]), x + 42, y + 3, 0xFFFFFFFF);
            context.drawTextWithShadow(textRenderer, Text.literal(UNITS[i][3]), x + 42, y + 13, 0xFFB8C6D8);
        }
        super.render(context, mouseX, mouseY, delta);
    }
}
