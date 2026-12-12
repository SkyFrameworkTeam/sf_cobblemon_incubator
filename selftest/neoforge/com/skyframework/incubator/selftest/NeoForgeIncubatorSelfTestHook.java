package com.skyframework.incubator.selftest;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Solo desarrollo (-Pselftest=true): lanza IncubatorSelfTest al arrancar el servidor si -Dsfincubator.selftest=true. */
@EventBusSubscriber(modid = "sf_cobblemon_incubator")
public final class NeoForgeIncubatorSelfTestHook {
	private NeoForgeIncubatorSelfTestHook() {
	}

	@SubscribeEvent
	public static void onStarted(ServerStartedEvent event) {
		if (IncubatorSelfTest.enabled()) {
			var level = event.getServer().overworld();
			IncubatorSelfTest.run(event.getServer(), name -> FakePlayerFactory.get(level, IncubatorSelfTest.profile(name)));
		}
	}
}
