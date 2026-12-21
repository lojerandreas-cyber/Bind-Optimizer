package de.bindsoptimizer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import de.bindsoptimizer.mixin.KeyMappingAccessor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Haelt die zusaetzlichen Tastenbelegungen und wendet sie auf die Aktionen an. */
public final class BindingStore {
	public static final class Entry {
		public final String action; // z. B. "key.jump"
		public final String key;    // z. B. "key.keyboard.x"
		final int keyCode;

		Entry(String action, String key, int keyCode) {
			this.action = action;
			this.key = key;
			this.keyCode = keyCode;
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("binds_optimizer.json");
	private static final List<Entry> ENTRIES = new ArrayList<>();
	/** Aktion -> aktuell gedrueckte Zusatztasten. */
	private static final Map<String, Set<Integer>> HELD = new HashMap<>();

	private BindingStore() {}

	public static List<Entry> entries() {
		return List.copyOf(ENTRIES);
	}

	/** Akzeptiert "x" oder "key.keyboard.x". Gibt null zurueck, wenn die Taste unbekannt ist. */
	public static String normalizeKey(String input) {
		String name = input.contains(".") ? input : "key.keyboard." + input.toLowerCase();
		try {
			InputConstants.Key key = InputConstants.getKey(name);
			return key.getType() == InputConstants.Type.KEYSYM ? name : null;
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	public static boolean add(String action, String keyName) {
		String normalized = normalizeKey(keyName);
		if (normalized == null) return false;
		int code = InputConstants.getKey(normalized).getValue();
		for (Entry e : ENTRIES) {
			if (e.action.equals(action) && e.keyCode == code) return true;
		}
		ENTRIES.add(new Entry(action, normalized, code));
		save();
		return true;
	}

	public static boolean remove(String action, String keyName) {
		String normalized = normalizeKey(keyName);
		if (normalized == null) return false;
		boolean removed = ENTRIES.removeIf(e -> e.action.equals(action) && e.key.equals(normalized));
		if (removed) {
			HELD.clear();
			save();
		}
		return removed;
	}

	public static KeyMapping findMapping(String action) {
		for (KeyMapping m : Minecraft.getInstance().options.keyMappings) {
			if (m.getName().equals(action)) return m;
		}
		return null;
	}

	/** Wird vom KeyboardHandler-Mixin bei jedem Tastenereignis aufgerufen. */
	public static void onKey(int keyCode, int action) {
		if (action == GLFW.GLFW_REPEAT || ENTRIES.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.screen != null) return;

		for (Entry e : ENTRIES) {
			if (e.keyCode != keyCode) continue;
			KeyMapping mapping = findMapping(e.action);
			if (mapping == null) continue;

			Set<Integer> held = HELD.computeIfAbsent(e.action, k -> new HashSet<>());
			if (action == GLFW.GLFW_PRESS) {
				held.add(keyCode);
				mapping.setDown(true);
				KeyMappingAccessor acc = (KeyMappingAccessor) mapping;
				acc.bindsoptimizer$setClickCount(acc.bindsoptimizer$getClickCount() + 1);
			} else if (action == GLFW.GLFW_RELEASE) {
				held.remove(keyCode);
				if (held.isEmpty()) {
					mapping.setDown(false);
				}
			}
		}
	}

	public static void clearHeld() {
		HELD.clear();
	}

	public static void load() {
		ENTRIES.clear();
		if (!Files.exists(FILE)) return;
		try (Reader reader = Files.newBufferedReader(FILE)) {
			JsonObject root = GSON.fromJson(reader, JsonObject.class);
			if (root == null || !root.has("bindings")) return;
			for (JsonElement el : root.getAsJsonArray("bindings")) {
				JsonObject o = el.getAsJsonObject();
				String action = o.get("action").getAsString();
				String key = normalizeKey(o.get("key").getAsString());
				if (key != null) {
					ENTRIES.add(new Entry(action, key, InputConstants.getKey(key).getValue()));
				}
			}
		} catch (IOException | RuntimeException e) {
			System.err.println("[Binds Optimizer] Konfiguration konnte nicht gelesen werden: " + e);
		}
	}

	private static void save() {
		JsonArray arr = new JsonArray();
		for (Entry e : ENTRIES) {
			JsonObject o = new JsonObject();
			o.addProperty("action", e.action);
			o.addProperty("key", e.key);
			arr.add(o);
		}
		JsonObject root = new JsonObject();
		root.add("bindings", arr);
		try (Writer writer = Files.newBufferedWriter(FILE)) {
			GSON.toJson(root, writer);
		} catch (IOException e) {
			System.err.println("[Binds Optimizer] Konfiguration konnte nicht gespeichert werden: " + e);
		}
	}
}
