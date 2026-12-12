package com.skyframework.incubator.client;

import com.skyframework.incubator.IncubatorMod;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@Mod(value = IncubatorMod.MOD_ID, dist = Dist.CLIENT)
public class IncubatorNeoForgeClient {
	public IncubatorNeoForgeClient(IEventBus modBus) {
		modBus.addListener((RegisterMenuScreensEvent event) -> event.register(IncubatorMod.INCUBATOR_MENU, IncubatorScreen::new));
		net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) ->
				EggTooltip.append(event.getItemStack(), event.getToolTip()));
	}
}
