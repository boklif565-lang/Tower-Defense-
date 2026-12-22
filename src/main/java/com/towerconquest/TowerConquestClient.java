package com.towerconquest;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class TowerConquestClient implements ClientModInitializer {
    private static KeyBinding openModes;
    private static KeyBinding openArmy;

    @Override
    public void onInitializeClient() {
        openModes = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.tower_conquest.open_modes", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.tower_conquest"));
        openArmy = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.tower_conquest.open_army", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_U, "category.tower_conquest"));

        ClientPlayNetworking.registerGlobalReceiver(TowerConquestMod.OPEN_MENU,
                (client, handler, buf, responseSender) -> client.execute(() -> client.setScreen(new ModeSelectScreen())));
        ClientPlayNetworking.registerGlobalReceiver(TowerConquestMod.SYNC_STATS, (client, handler, buf, responseSender) -> {
            int mana = buf.readInt();
            int wave = buf.readInt();
            String mode = buf.readString(16);
            client.execute(() -> TcHud.update(mana, wave, mode));
        });

        HudRenderCallback.EVENT.register((context, tickDelta) -> TcHud.render(context));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openModes.wasPressed()) {
                if (client.player != null) client.setScreen(new ModeSelectScreen());
            }
            while (openArmy.wasPressed()) {
                if (client.player != null) client.setScreen(new UnitSelectScreen());
            }
        });
    }

    static void sendString(net.minecraft.util.Identifier channel, String value) {
        var buffer = PacketByteBufs.create();
        buffer.writeString(value);
        ClientPlayNetworking.send(channel, buffer);
    }
}
