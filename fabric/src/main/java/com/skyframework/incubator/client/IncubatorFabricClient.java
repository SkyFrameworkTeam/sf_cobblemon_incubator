package com.skyframework.incubator.client;

import com.skyframework.incubator.IncubatorMod;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screens.MenuScreens;

public class IncubatorFabricClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		MenuScreens.register(IncubatorMod.INCUBATOR_MENU, IncubatorScreen::new);
		net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> EggTooltip.append(stack, lines));
	}
}
