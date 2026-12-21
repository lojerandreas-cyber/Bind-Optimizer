package de.bindsoptimizer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public class BindsOptimizerClient implements ClientModInitializer {
	public static final String MOD_ID = "binds_optimizer";

	/** Wird vom Befehl /bind gesetzt; das Menue oeffnet im naechsten Tick, wenn der Chat zu ist. */
	public static boolean openMenuRequested = false;

	@Override
	public void onInitializeClient() {
		BindingStore.load();
		BindsCommand.register();
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (openMenuRequested && mc.screen == null && mc.player != null) {
				openMenuRequested = false;
				mc.setScreen(new BindScreen());
				return;
			}
			// Beim Oeffnen eines Menues setzt Minecraft alle Tasten zurueck; unseren Zustand ebenfalls.
			if (mc.screen != null) {
				BindingStore.clearHeld();
			}
			BindingStore.tickMouse(mc);
		});
	}
}
