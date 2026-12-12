package com.skyframework.incubator.client;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.Species;
import com.skyframework.incubator.EggGender;
import com.skyframework.incubator.EggHelper;
import com.skyframework.incubator.IncubatorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pantalla de la incubadora. Por fila: hueco, especie con el sexo (♂ azul / ♀ rosa / ⚲ gris), tiempo o "¡Listo!",
 * botón Recibir (solo listo) y Descartar (siempre, doble clic). Debajo: descartar todos los machos / hembras (doble clic,
 * dice cuántos). Con más de {@link IncubatorMenu#PAGE_ROWS} huecos, páginas.
 */
public class IncubatorScreen extends AbstractContainerScreen<IncubatorMenu> {

	private static final int BG = 0xFFC6C6C6;
	private static final int DARK = 0xFF555555;
	private static final int LIGHT = 0xFFFFFFFF;
	private static final int SLOT_BG = 0xFF8B8B8B;
	/** Ticks que dura un botón "armado" esperando el segundo clic de confirmación. */
	private static final int CONFIRM_TICKS = 80;

	private final Button[] accept;
	private final Button[] discard;
	private Button prev;
	private Button next;
	private Button discardMales;
	private Button discardFemales;
	private int armedId = -1;
	private int armedTicks;

	public IncubatorScreen(IncubatorMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		this.accept = new Button[menu.rows()];
		this.discard = new Button[menu.rows()];
		this.imageWidth = 176;
		this.imageHeight = IncubatorMenu.inventoryTop(menu.rows()) + 82;
		this.inventoryLabelY = IncubatorMenu.inventoryTop(menu.rows()) - 10;
	}

	@Override
	protected void init() {
		super.init();
		for (int i = 0; i < menu.rows(); i++) {
			int y = topPos + IncubatorMenu.EGG_Y + i * IncubatorMenu.ROW_H - 1;
			int row = i;
			accept[i] = addRenderableWidget(Button.builder(Component.literal("✔"), b -> click(IncubatorMenu.ACCEPT + row))
					.bounds(leftPos + 131, y + 1, 16, 16)
					.tooltip(Tooltip.create(Component.translatable("sf_cobblemon_incubator.gui.accept.tooltip")))
					.build());
			discard[i] = addRenderableWidget(Button.builder(Component.literal("✖"), b -> confirmThen(IncubatorMenu.DISCARD + row))
					.bounds(leftPos + 151, y + 1, 16, 16)
					.build());
		}
		int massY = topPos + IncubatorMenu.EGG_Y + menu.rows() * IncubatorMenu.ROW_H + 2;
		discardMales = addRenderableWidget(Button.builder(Component.empty(), b -> confirmThen(IncubatorMenu.DISCARD_MALES))
				.bounds(leftPos + 7, massY, 80, 16).build());
		discardFemales = addRenderableWidget(Button.builder(Component.empty(), b -> confirmThen(IncubatorMenu.DISCARD_FEMALES))
				.bounds(leftPos + 89, massY, 80, 16).build());
		if (menu.pages() > 1) {
			prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> click(IncubatorMenu.PREV))
					.bounds(leftPos + 116, topPos + 4, 12, 12).build());
			next = addRenderableWidget(Button.builder(Component.literal(">"), b -> click(IncubatorMenu.NEXT))
					.bounds(leftPos + 158, topPos + 4, 12, 12).build());
		}
		updateButtons();
	}

	private void click(int id) {
		armedId = -1;
		if (minecraft != null && minecraft.gameMode != null) {
			minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
		}
	}

	/** Primer clic arma el botón (muestra la confirmación); el segundo, antes de {@link #CONFIRM_TICKS}, lo ejecuta. */
	private void confirmThen(int id) {
		if (armedId == id) {
			click(id);
		} else {
			armedId = id;
			armedTicks = CONFIRM_TICKS;
		}
		updateButtons();
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		if (armedId >= 0 && --armedTicks <= 0) {
			armedId = -1;
		}
		updateButtons();
	}

	private void updateButtons() {
		for (int i = 0; i < menu.rows(); i++) {
			if (accept[i] == null) {
				continue;
			}
			ItemStack egg = menu.egg(i);
			boolean exists = menu.rowExists(i);
			accept[i].visible = exists;
			discard[i].visible = exists;
			accept[i].active = EggHelper.isReady(egg);
			discard[i].active = EggHelper.isEgg(egg);
			boolean armed = armedId == IncubatorMenu.DISCARD + i;
			discard[i].setMessage(Component.literal(armed ? "?" : "✖"));
			discard[i].setTooltip(Tooltip.create(Component.translatable(armed
					? "sf_cobblemon_incubator.gui.reject.confirm" : "sf_cobblemon_incubator.gui.reject.tooltip")));
		}
		if (discardMales != null) {
			massButton(discardMales, IncubatorMenu.DISCARD_MALES, menu.males(), "male");
			massButton(discardFemales, IncubatorMenu.DISCARD_FEMALES, menu.females(), "female");
		}
		if (prev != null) {
			prev.active = menu.page() > 0;
			next.active = menu.page() < menu.pages() - 1;
		}
	}

	private void massButton(Button button, int id, int count, String gender) {
		boolean armed = armedId == id;
		button.active = count > 0;
		button.setMessage(Component.translatable(armed ? "sf_cobblemon_incubator.gui.discard_all.confirm"
				: "sf_cobblemon_incubator.gui.discard_all." + gender, count));
		button.setTooltip(Tooltip.create(Component.translatable("sf_cobblemon_incubator.gui.discard_all.tooltip." + gender, count)));
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
		int x = leftPos;
		int y = topPos;
		graphics.fill(x, y, x + imageWidth, y + imageHeight, BG);
		graphics.fill(x, y, x + imageWidth, y + 1, LIGHT);
		graphics.fill(x, y, x + 1, y + imageHeight, LIGHT);
		graphics.fill(x, y + imageHeight - 1, x + imageWidth, y + imageHeight, DARK);
		graphics.fill(x + imageWidth - 1, y, x + imageWidth, y + imageHeight, DARK);
		for (int i = 0; i < menu.slots.size(); i++) {
			Slot slot = menu.slots.get(i);
			if (i < menu.rows() && !menu.rowExists(i)) {
				continue; // última página incompleta
			}
			int sx = x + slot.x - 1;
			int sy = y + slot.y - 1;
			graphics.fill(sx, sy, sx + 18, sy + 18, DARK);
			graphics.fill(sx + 1, sy + 1, sx + 18, sy + 18, LIGHT);
			graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, SLOT_BG);
		}
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(font, font.substrByWidth(title, menu.pages() > 1 ? 104 : 160).getString(), titleLabelX, titleLabelY, 0x404040, false);
		graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);
		if (menu.pages() > 1) {
			String page = (menu.page() + 1) + "/" + menu.pages();
			graphics.drawString(font, page, 143 - font.width(page) / 2, 6, 0x404040, false);
		}
		for (int i = 0; i < menu.rows(); i++) {
			if (!menu.rowExists(i)) {
				continue;
			}
			ItemStack egg = menu.egg(i);
			int y = IncubatorMenu.EGG_Y + i * IncubatorMenu.ROW_H - 1;
			if (!EggHelper.isEgg(egg)) {
				graphics.drawString(font, font.substrByWidth(Component.translatable("sf_cobblemon_incubator.gui.empty"), 80).getString(), 47, y + 5, 0x707070, false);
				continue;
			}
			boolean ready = EggHelper.isReady(egg);
			boolean shiny = ready && EggHelper.info(egg).getBoolean("shiny");
			String gender = EggGender.revealed(egg);
			String symbol = EggGender.symbol(gender);
			int reserved = (shiny ? 10 : 0) + (symbol.isEmpty() ? 0 : 10);
			String name = font.substrByWidth(speciesName(egg), 80 - reserved).getString();
			graphics.drawString(font, name, 47, y + 1, 0x202020, false);
			int after = 47 + font.width(name) + 3;
			if (!symbol.isEmpty()) {
				graphics.drawString(font, symbol, after, y + 1, EggGender.color(gender), false);
				after += font.width(symbol) + 3;
			}
			if (shiny) {
				graphics.drawString(font, "★", after, y + 1, 0xD4A017, false);
			}
			if (ready) {
				graphics.drawString(font, Component.translatable("sf_cobblemon_incubator.gui.ready"), 47, y + 9, 0x2E7D32, false);
			} else {
				graphics.drawString(font, time(EggHelper.getTimer(egg)), 47, y + 9, 0x404040, false);
			}
		}
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		renderTooltip(graphics, mouseX, mouseY);
		// Detalles del Pokémon al pasar el ratón por la fila de un huevo.
		for (int i = 0; i < menu.rows(); i++) {
			int rowY = topPos + IncubatorMenu.EGG_Y + i * IncubatorMenu.ROW_H - 1;
			if (menu.rowExists(i) && mouseX >= leftPos + 46 && mouseX < leftPos + 128 && mouseY >= rowY && mouseY < rowY + IncubatorMenu.ROW_H) {
				ItemStack egg = menu.egg(i);
				if (EggHelper.isReady(egg)) {
					graphics.renderComponentTooltip(font, details(egg), mouseX, mouseY);
				} else if (EggHelper.isEgg(egg)) {
					List<Component> lines = new ArrayList<>();
					lines.add(speciesName(egg));
					genderLine(egg, lines);
					lines.add(Component.translatable("sf_cobblemon_incubator.gui.time_left", time(EggHelper.getTimer(egg))));
					graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
				}
			}
		}
	}

	/** Línea "Sexo: ♂ Macho" (solo el sexo: ni IVs ni naturaleza antes de que esté listo). */
	static void genderLine(ItemStack egg, List<Component> lines) {
		String gender = EggGender.revealed(egg);
		if (!gender.isEmpty()) {
			lines.add(Component.translatable("sf_cobblemon_incubator.gui.gender",
					Component.literal(EggGender.symbol(gender) + " ").append(Component.translatable("sf_cobblemon_incubator.gender." + gender)))
					.withColor(EggGender.color(gender) & 0xFFFFFF));
		}
	}

	private List<Component> details(ItemStack egg) {
		CompoundTag info = EggHelper.info(egg);
		List<Component> lines = new ArrayList<>();
		lines.add(speciesName(egg));
		genderLine(egg, lines);
		lines.add(Component.translatable(info.getBoolean("shiny") ? "sf_cobblemon_incubator.gui.shiny_yes" : "sf_cobblemon_incubator.gui.shiny_no"));
		if (info.contains("nature")) {
			lines.add(Component.translatable("sf_cobblemon_incubator.gui.nature",
					Component.translatable("cobblemon.nature." + path(info.getString("nature")))));
		}
		if (info.contains("ability")) {
			lines.add(Component.translatable("sf_cobblemon_incubator.gui.ability",
					Component.translatable("cobblemon.ability." + path(info.getString("ability")))));
		}
		if (info.getInt("ivKnown") > 0) {
			lines.add(Component.translatable("sf_cobblemon_incubator.gui.ivs", info.getInt("ivTotal"), info.getInt("ivKnown") * 31));
		}
		return lines;
	}

	private static String path(String id) {
		ResourceLocation rl = ResourceLocation.tryParse(id.toLowerCase(Locale.ROOT));
		return rl == null ? id.toLowerCase(Locale.ROOT) : rl.getPath();
	}

	private static Component speciesName(ItemStack egg) {
		String raw = EggHelper.speciesName(egg);
		if (raw.isEmpty()) {
			return Component.translatable("sf_cobblemon_incubator.gui.unknown_species");
		}
		String[] parts = raw.split(" ", 2);
		Species species = PokemonSpecies.getByName(parts[0].toLowerCase(Locale.ROOT));
		MutableComponent name = species != null ? species.getTranslatedName().copy() : Component.literal(parts[0]);
		if (parts.length > 1) {
			name.append(" " + parts[1]);
		}
		return name;
	}

	private static String time(int ticks) {
		int seconds = Math.max(0, ticks / 20);
		return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
	}
}
