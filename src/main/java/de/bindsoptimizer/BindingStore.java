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

/** Haelt die zusaetzlichen Tastenbelegungen (Tastatur + Maus) und wendet sie auf die Aktionen an. */
public final class BindingStore {
	public static final class Entry {
		public final String action; // z. B. "key.jump"
		public final String key;    // z. B. "key.keyboard.x" oder "key.mouse.4"
		public final boolean mouse;
		final int keyCode;          // Tastatur: GLFW-Key, Maus: Button-Index

		Entry(String action, String key, boolean mouse, int keyCode) {
			this.action = action;
			this.key = key;
			this.mouse = mouse;
			this.keyCode = keyCode;
		}

		public InputConstants.Key inputKey() {
			return InputConstants.getKey(key);
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("binds_optimizer.json");
	private static final List<Entry> ENTRIES = new ArrayList<>();
	/** Aktion -> aktuell gedrueckte Zusatztasten (Tastatur und Maus). */
	private static final Map<String, Set<String>> HELD = new HashMap<>();
	/** Maus-Eintraege (Key-Name) -> war im letzten Tick gedrueckt. */
	private static final Set<String> MOUSE_DOWN = new HashSet<>();

	private BindingStore() {}

	public static List<Entry> entries() {
		return List.copyOf(ENTRIES);
	}

	public static List<Entry> entriesFor(String action) {
		List<Entry> out = new ArrayList<>();
		for (Entry e : ENTRIES) {
			if (e.action.equals(action)) out.add(e);
		}
		return out;
	}

	/** Akzeptiert "x", "key.keyboard.x" oder "key.mouse.4". Gibt null zurueck, wenn unbekannt. */
	public static String normalizeKey(String input) {
		String name = input.contains(".") ? input : "key.keyboard." + input.toLowerCase();
		try {
			InputConstants.Key key = InputConstants.getKey(name);
			InputConstants.Type type = key.getType();
			return (type == InputConstants.Type.KEYSYM || type == InputConstants.Type.MOUSE) ? name : null;
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	private static Entry makeEntry(String action, String normalizedName) {
		InputConstants.Key key = InputConstants.getKey(normalizedName);
		return new Entry(action, normalizedName, key.getType() == InputConstants.Type.MOUSE, key.getValue());
	}

	public static boolean add(String action, String keyName) {
		String normalized = normalizeKey(keyName);
		if (normalized == null) return false;
		for (Entry e : ENTRIES) {
			if (e.action.equals(action) && e.key.equals(normalized)) return true;
		}
		ENTRIES.add(makeEntry(action, normalized));
		save();
		return true;
	}

	public static boolean addKeyboard(String action, int glfwKey) {
		return add(action, InputConstants.Type.KEYSYM.getOrCreate(glfwKey).getName());
	}

	public static boolean addMouse(String action, int button) {
		return add(action, InputConstants.Type.MOUSE.getOrCreate(button).getName());
	}

	public static boolean remove(String action, String keyName) {
		String normalized = normalizeKey(keyName);
		if (normalized == null) return false;
		boolean removed = ENTRIES.removeIf(e -> e.action.equals(action) && e.key.equals(normalized));
		if (removed) {
			clearHeld();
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

	private static void press(KeyMapping mapping, String action, String keyName) {
		HELD.computeIfAbsent(action, k -> new HashSet<>()).add(keyName);
		mapping.setDown(true);
		KeyMappingAccessor acc = (KeyMappingAccessor) mapping;
		acc.bindsoptimizer$setClickCount(acc.bindsoptimizer$getClickCount() + 1);
	}

	private static void release(KeyMapping mapping, String action, String keyName) {
		Set<String> held = HELD.computeIfAbsent(action, k -> new HashSet<>());
		held.remove(keyName);
		if (held.isEmpty()) {
			mapping.setDown(false);
		}
	}

	/** Wird vom KeyboardHandler-Mixin bei jedem Tastenereignis aufgerufen. */
	public static void onKey(int keyCode, int action) {
		if (action == GLFW.GLFW_REPEAT || ENTRIES.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.screen != null) return;

		for (Entry e : ENTRIES) {
			if (e.mouse || e.keyCode != keyCode) continue;
			KeyMapping mapping = findMapping(e.action);
			if (mapping == null) continue;
			if (action == GLFW.GLFW_PRESS) {
				press(mapping, e.action, e.key);
			} else if (action == GLFW.GLFW_RELEASE) {
				release(mapping, e.action, e.key);
			}
		}
	}

	/** Wird jeden Client-Tick aufgerufen und fragt die Maustasten ab. */
	public static void tickMouse(Minecraft mc) {
		if (ENTRIES.isEmpty()) return;
		long window = mc.getWindow().handle();
		boolean inMenu = mc.screen != null;

		for (Entry e : ENTRIES) {
			if (!e.mouse) continue;
			boolean down = GLFW.glfwGetMouseButton(window, e.keyCode) == GLFW.GLFW_PRESS;
			if (inMenu) {
				// Im Menue nichts ausloesen, Zustand nur nachfuehren.
				if (down) MOUSE_DOWN.add(e.key); else MOUSE_DOWN.remove(e.key);
				continue;
			}
			boolean was = MOUSE_DOWN.contains(e.key);
			if (down == was) continue;
			if (down) MOUSE_DOWN.add(e.key); else MOUSE_DOWN.remove(e.key);
			KeyMapping mapping = findMapping(e.action);
			if (mapping == null) continue;
			if (down) {
				press(mapping, e.action, e.key);
			} else {
				release(mapping, e.action, e.key);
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
					ENTRIES.add(makeEntry(action, key));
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
