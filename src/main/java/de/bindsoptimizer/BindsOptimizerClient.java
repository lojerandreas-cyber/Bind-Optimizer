package de.bindsoptimizer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public class BindsOptimizerClient implements ClientModInitializer {
	public static final String MOD_ID = "binds_optimizer";

	@Override
	public void onInitializeClient() {
		BindingStore.load();
		BindsCommand.register();
		// Beim Oeffnen eines Menues setzt Minecraft alle Tasten zurueck; unseren Zustand ebenfalls.
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.screen != null) {
				BindingStore.clearHeld();
			}
		});
	}
}
