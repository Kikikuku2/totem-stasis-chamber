package com.example.totemstasischamber;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;

public class TotemStasisChamberClientMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Client-side initialization if needed
        // Could add HUD rendering for linked totems, etc.
    }
}