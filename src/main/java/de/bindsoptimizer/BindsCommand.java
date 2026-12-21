package de.bindsoptimizer;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Client-Befehle: /bind (Menue) und /binds list | add <aktion> <taste> | remove <aktion> <taste> */
public final class BindsCommand {
	private BindsCommand() {}

	private static final SuggestionProvider<FabricClientCommandSource> ACTIONS = (ctx, builder) -> {
		List<String> names = new ArrayList<>();
		for (KeyMapping m : Minecraft.getInstance().options.keyMappings) {
			names.add(m.getName());
		}
		return SharedSuggestionProvider.suggest(names, builder);
	};

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			dispatcher.register(ClientCommandManager.literal("bind").executes(ctx -> {
				BindsOptimizerClient.openMenuRequested = true;
				return 1;
			}));

			dispatcher.register(ClientCommandManager.literal("binds")
				.executes(ctx -> {
					BindsOptimizerClient.openMenuRequested = true;
					return 1;
				})
				.then(ClientCommandManager.literal("list").executes(ctx -> {
					var entries = BindingStore.entries();
					if (entries.isEmpty()) {
						ctx.getSource().sendFeedback(Component.literal("Keine Zusatztasten gesetzt."));
					}
					for (BindingStore.Entry e : entries) {
						ctx.getSource().sendFeedback(Component.literal(e.action + "  <-  " + e.key));
					}
					return entries.size();
				}))
				.then(ClientCommandManager.literal("add")
					.then(ClientCommandManager.argument("action", StringArgumentType.word()).suggests(ACTIONS)
						.then(ClientCommandManager.argument("key", StringArgumentType.word()).executes(ctx -> {
							String action = StringArgumentType.getString(ctx, "action");
							String key = StringArgumentType.getString(ctx, "key");
							if (BindingStore.findMapping(action) == null) {
								ctx.getSource().sendError(Component.literal("Unbekannte Aktion: " + action));
								return 0;
							}
							if (!BindingStore.add(action, key)) {
								ctx.getSource().sendError(Component.literal("Unbekannte Taste: " + key));
								return 0;
							}
							ctx.getSource().sendFeedback(Component.literal("Zusatztaste hinzugefuegt: " + action + " <- " + key));
							return 1;
						}))))
				.then(ClientCommandManager.literal("remove")
					.then(ClientCommandManager.argument("action", StringArgumentType.word()).suggests(ACTIONS)
						.then(ClientCommandManager.argument("key", StringArgumentType.word()).executes(ctx -> {
							String action = StringArgumentType.getString(ctx, "action");
							String key = StringArgumentType.getString(ctx, "key");
							if (BindingStore.remove(action, key)) {
								ctx.getSource().sendFeedback(Component.literal("Zusatztaste entfernt."));
								return 1;
							}
							ctx.getSource().sendError(Component.literal("Diese Belegung gibt es nicht."));
							return 0;
						}))))
			);
		});
	}
}
