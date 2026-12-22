package com.towerconquest;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class TowerConquestClient implements ClientModInitializer {
    public static final net.minecraft.client.render.entity.model.EntityModelLayer UNIT_MODEL_LAYER =
            new net.minecraft.client.render.entity.model.EntityModelLayer(new Identifier(TowerConquestMod.MOD_ID, "unit"), "main");

    private static KeyBinding openModes;
    private static KeyBinding openArmy;
    private static KeyBinding possess;
    private static KeyBinding quickZ;
    private static KeyBinding quickX;
    private static KeyBinding quickC;
    private static KeyBinding quickV;
    private static int controlPacketTicks;

    private static final String[] QUICK_UNITS = {"ronin", "rune_knight", "storm_mage", "hrun"};

    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(UNIT_MODEL_LAYER, () ->
                TexturedModelData.of(BipedEntityModel.getModelData(new Dilation(0.0F), 0.0F), 64, 64));
        EntityRendererRegistry.register(ModEntities.RONIN, UnitEntityRenderer::new);
        EntityRendererRegistry.register(ModEntities.HRUN, UnitEntityRenderer::new);
        EntityRendererRegistry.register(ModEntities.GOLEM, UnitEntityRenderer::new);
        EntityRendererRegistry.register(ModEntities.STORM_MAGE, UnitEntityRenderer::new);
        EntityRendererRegistry.register(ModEntities.BURROWER, UnitEntityRenderer::new);
        EntityRendererRegistry.register(ModEntities.RUNE_KNIGHT, UnitEntityRenderer::new);
        EntityRendererRegistry.register(ModEntities.CHICKEN_KNIGHT, UnitEntityRenderer::new);
        EntityRendererRegistry.register(ModEntities.GOBLIN_ACCOUNTANT, UnitEntityRenderer::new);
        EntityRendererRegistry.register(ModEntities.TOWER_CORE, UnitEntityRenderer::new);

        openModes = key("key.tower_conquest.open_modes", GLFW.GLFW_KEY_M);
        openArmy = key("key.tower_conquest.open_army", GLFW.GLFW_KEY_U);
        possess = key("key.tower_conquest.possess", GLFW.GLFW_KEY_G);
        quickZ = key("key.tower_conquest.quick_z", GLFW.GLFW_KEY_Z);
        quickX = key("key.tower_conquest.quick_x", GLFW.GLFW_KEY_X);
        quickC = key("key.tower_conquest.quick_c", GLFW.GLFW_KEY_C);
        quickV = key("key.tower_conquest.quick_v", GLFW.GLFW_KEY_V);

        ClientPlayNetworking.registerGlobalReceiver(TowerConquestMod.OPEN_MENU,
                (client, handler, buf, responseSender) -> client.execute(() -> client.setScreen(new ModeSelectScreen())));
        ClientPlayNetworking.registerGlobalReceiver(TowerConquestMod.SYNC_STATS, (client, handler, buf, responseSender) -> {
            int mana = buf.readInt();
            int rate = buf.readInt();
            int level = buf.readInt();
            int upgradeCost = buf.readInt();
            int wave = buf.readInt();
            String mode = buf.readString(16);
            String difficulty = buf.readString(16);
            float redTower = buf.readFloat();
            float blueTower = buf.readFloat();
            boolean piloting = buf.readBoolean();
            client.execute(() -> TcHud.update(mana, rate, level, upgradeCost, wave, mode, difficulty,
                    redTower, blueTower, piloting));
        });

        HudRenderCallback.EVENT.register((context, tickDelta) -> TcHud.render(context));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            while (openModes.wasPressed()) client.setScreen(new ModeSelectScreen());
            while (openArmy.wasPressed()) client.setScreen(new UnitSelectScreen());
            while (possess.wasPressed()) ClientPlayNetworking.send(TowerConquestMod.POSSESS_UNIT, PacketByteBufs.create());
            while (quickZ.wasPressed()) sendString(TowerConquestMod.SUMMON_UNIT, QUICK_UNITS[0]);
            while (quickX.wasPressed()) sendString(TowerConquestMod.SUMMON_UNIT, QUICK_UNITS[1]);
            while (quickC.wasPressed()) sendString(TowerConquestMod.SUMMON_UNIT, QUICK_UNITS[2]);
            while (quickV.wasPressed()) sendString(TowerConquestMod.SUMMON_UNIT, QUICK_UNITS[3]);

            if (client.player.getVehicle() instanceof UnitEntity) {
                controlPacketTicks++;
                if (controlPacketTicks % 2 == 0) {
                    float forward = 0.0F;
                    float strafe = 0.0F;
                    if (client.options.forwardKey.isPressed()) forward += 1.0F;
                    if (client.options.backKey.isPressed()) forward -= 1.0F;
                    if (client.options.leftKey.isPressed()) strafe += 1.0F;
                    if (client.options.rightKey.isPressed()) strafe -= 1.0F;
                    var buffer = PacketByteBufs.create();
                    buffer.writeFloat(strafe);
                    buffer.writeFloat(forward);
                    buffer.writeFloat(client.player.getYaw());
                    buffer.writeBoolean(client.options.jumpKey.isPressed());
                    ClientPlayNetworking.send(TowerConquestMod.CONTROL_UNIT, buffer);
                }
            } else {
                controlPacketTicks = 0;
            }
        });
    }

    private static KeyBinding key(String translationKey, int keyCode) {
        return KeyBindingHelper.registerKeyBinding(new KeyBinding(translationKey,
                InputUtil.Type.KEYSYM, keyCode, "category.tower_conquest"));
    }

    static void sendString(Identifier channel, String value) {
        var buffer = PacketByteBufs.create();
        buffer.writeString(value);
        ClientPlayNetworking.send(channel, buffer);
    }
}