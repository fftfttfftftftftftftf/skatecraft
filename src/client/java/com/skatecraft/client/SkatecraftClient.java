package com.skatecraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.skatecraft.SkateHudState;
import com.skatecraft.SkateInput;
import com.skatecraft.Skatecraft;
import com.skatecraft.entity.SkateboardEntity;
import com.skatecraft.network.BailPayload;
import com.skatecraft.network.RagdollPayload;
import com.skatecraft.network.RamPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public class SkatecraftClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Skatecraft.id("main"));
    public static KeyMapping flipKey;
    public static KeyMapping grabKey;
    public static KeyMapping manualKey;

    @Override
    public void onInitializeClient() {
        flipKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.skatecraft.flip", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY));
        grabKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.skatecraft.grab", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY));
        manualKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.skatecraft.manual", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY));

        EntityRendererRegistry.register(Skatecraft.SKATEBOARD, SkateboardRenderer::new);
        EntityRendererRegistry.register(Skatecraft.SKATE_KING, SkateKingRenderer::new);
        EntityRendererRegistry.register(Skatecraft.SKELLY, SkateboardSkellyRenderer::new);
        EntityRendererRegistry.register(Skatecraft.HYPERHEART, HyperheartRenderer::new);
        EntityRendererRegistry.register(Skatecraft.SKATEBOARD_PROJECTILE, ctx -> new ThrownItemRenderer<>(ctx, 1.6f, true));
        HudElementRegistry.addLast(Skatecraft.id("hud"), new SkateHud());

        SkateInput.bailSender = speed -> {
            ClientPlayNetworking.send(new BailPayload(speed));
            WastedClient.start();
        };

        ClientTickEvents.START_CLIENT_TICK.register(SkatecraftClient::readInput);

        ClientPlayNetworking.registerGlobalReceiver(RagdollPayload.TYPE,
                (payload, context) -> RagdollClient.start(payload.entityId(), payload.ticks(), payload.settled()));

        ClientPlayNetworking.registerGlobalReceiver(RamPayload.TYPE, (payload, context) -> {
            if (context.player() != null && context.player().getVehicle() instanceof SkateboardEntity board) {
                board.onRammed(payload.targetName());
            }
        });
    }

    private static void readInput(Minecraft mc) {
        SkateHudState.tick();
        WastedClient.tick(mc);
        RagdollClient.tick(mc);
        boolean playing = mc.player != null && mc.screen == null;
        SkateInput.forward = playing && mc.options.keyUp.isDown();
        SkateInput.back = playing && mc.options.keyDown.isDown();
        SkateInput.left = playing && mc.options.keyLeft.isDown();
        SkateInput.right = playing && mc.options.keyRight.isDown();
        SkateInput.jump = playing && mc.options.keyJump.isDown();
        SkateInput.grab = playing && grabKey.isDown();
        SkateInput.flipHeld = playing && flipKey.isDown();
        while (flipKey.consumeClick()) {
            if (playing) SkateInput.queueFlip();
        }
        while (manualKey.consumeClick()) {
            if (playing) SkateInput.queueManual();
        }
    }
}
