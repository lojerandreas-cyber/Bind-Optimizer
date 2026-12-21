package de.bindsoptimizer;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Menue zum Verwalten der Zusatzbelegungen. Oeffnen mit /bind. */
public class BindScreen extends Screen {
	private static final int COL_W = 200;
	private static final int ROW_H = 22;
	private static final int TOP = 36;

	private final List<KeyMapping> actions = new ArrayList<>();
	private int page = 0;
	private String selected = null;
	private boolean listening = false;

	public BindScreen() {
		super(Component.literal("Zusatzbelegungen"));
		for (KeyMapping m : Minecraft.getInstance().options.keyMappings) {
			actions.add(m);
		}
		actions.sort(Comparator.comparing(m -> Component.translatable(m.getName()).getString()));
	}

	private int rowsPerPage() {
		return Math.max(4, (this.height - TOP - 50) / ROW_H);
	}

	@Override
	protected void init() {
		rebuild();
	}

	private void rebuild() {
		this.clearWidgets();
		int perPage = rowsPerPage();
		int maxPage = Math.max(0, (actions.size() - 1) / perPage);
		page = Math.min(page, maxPage);

		int leftX = this.width / 2 - COL_W - 10;
		int rightX = this.width / 2 + 10;

		// Linke Spalte: Aktionen
		int start = page * perPage;
		for (int i = 0; i < perPage && start + i < actions.size(); i++) {
			KeyMapping m = actions.get(start + i);
			int extra = BindingStore.entriesFor(m.getName()).size();
			String label = Component.translatable(m.getName()).getString() + (extra > 0 ? "  (+" + extra + ")" : "");
			String prefix = m.getName().equals(selected) ? "> " : "";
			this.addRenderableWidget(Button.builder(Component.literal(prefix + label), b -> {
				selected = m.getName();
				listening = false;
				rebuild();
			}).bounds(leftX, TOP + i * ROW_H, COL_W, 20).build());
		}
		int navY = TOP + perPage * ROW_H + 2;
		Button prev = Button.builder(Component.literal("<"), b -> { page--; rebuild(); })
			.bounds(leftX, navY, 40, 20).build();
		prev.active = page > 0;
		this.addRenderableWidget(prev);
		Button next = Button.builder(Component.literal(">"), b -> { page++; rebuild(); })
			.bounds(leftX + COL_W - 40, navY, 40, 20).build();
		next.active = page < maxPage;
		this.addRenderableWidget(next);

		// Rechte Spalte: Belegungen der gewaehlten Aktion
		if (selected != null) {
			int y = TOP + 16;
			for (BindingStore.Entry e : BindingStore.entriesFor(selected)) {
				Component keyName = e.inputKey().getDisplayName();
				this.addRenderableWidget(Button.builder(keyName, b -> {}).bounds(rightX, y, COL_W - 24, 20).build())
					.active = false;
				String keyId = e.key;
				this.addRenderableWidget(Button.builder(Component.literal("X"), b -> {
					BindingStore.remove(selected, keyId);
					rebuild();
				}).bounds(rightX + COL_W - 20, y, 20, 20).build());
				y += ROW_H;
			}
			Component addLabel = listening
				? Component.literal("Taste oder Maustaste druecken ... (ESC = Abbrechen)")
				: Component.literal("+ Neue Belegung");
			this.addRenderableWidget(Button.builder(addLabel, b -> {
				listening = true;
				rebuild();
			}).bounds(rightX, y + 4, COL_W, 20).build());
		}

		this.addRenderableWidget(Button.builder(Component.literal("Fertig"), b -> this.onClose())
			.bounds(this.width / 2 - 50, this.height - 28, 100, 20).build());
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		super.render(g, mouseX, mouseY, delta);
		g.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
		int rightX = this.width / 2 + 10;
		if (selected == null) {
			g.drawString(this.font, Component.literal("Links eine Aktion waehlen."), rightX, TOP + 6, 0xFFAAAAAA);
		} else {
			g.drawString(this.font, Component.translatable(selected), rightX, TOP + 4, 0xFFFFFF55);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (listening && selected != null) {
			if (event.key() != GLFW.GLFW_KEY_ESCAPE) {
				BindingStore.addKeyboard(selected, event.key());
			}
			listening = false;
			rebuild();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (listening && selected != null) {
			BindingStore.addMouse(selected, event.button());
			listening = false;
			rebuild();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
