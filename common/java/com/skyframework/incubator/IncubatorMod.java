package com.skyframework.incubator;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Común a Fabric y NeoForge. Los objetos registrados los rellena la clase de entrada de cada loader
 * (IncubatorFabric / IncubatorNeoForge), el resto del código solo los lee.
 */
public final class IncubatorMod {

	public static final String MOD_ID = "sf_cobblemon_incubator";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/**
	 * Niveles de incubadora. BASIC es la de siempre ("incubator", 3 huecos fijos): mismo id y mismo formato guardado, así
	 * que las incubadoras ya colocadas siguen igual. El resto tiene los huecos en la config.
	 */
	public enum Tier {
		BASIC("incubator", 3),
		IRON("iron_incubator", 6),
		DIAMOND("diamond_incubator", 12),
		NETHERITE("netherite_incubator", 18);

		public final String id;
		public final int defaultSlots;

		Tier(String id, int defaultSlots) {
			this.id = id;
			this.defaultSlots = defaultSlots;
		}

		/** Huecos de este nivel según la config (BASIC siempre 3). Entre 1 y {@link #MAX_SLOTS}. */
		public int slots() {
			if (this == BASIC) {
				return defaultSlots;
			}
			Integer configured = Config.get().tierSlots == null ? null : Config.get().tierSlots.get(name().toLowerCase(java.util.Locale.ROOT));
			int value = configured == null ? defaultSlots : configured;
			return Math.max(1, Math.min(MAX_SLOTS, value));
		}
	}

	/** Máximo de huecos que admite cualquier nivel (y el que se usa al leer el NBT, para no perder huevos). */
	public static final int MAX_SLOTS = 54;

	public static final Map<Tier, Block> BLOCKS = new EnumMap<>(Tier.class);
	public static final Map<Tier, Item> ITEMS = new EnumMap<>(Tier.class);
	/** La básica, por compatibilidad con el código y las pruebas anteriores. */
	public static Block INCUBATOR_BLOCK;
	public static Item INCUBATOR_ITEM;
	public static BlockEntityType<IncubatorBlockEntity> INCUBATOR_BE;
	public static MenuType<IncubatorMenu> INCUBATOR_MENU;
	/**
	 * Abre el menú enviando al cliente el número de huecos (cada loader lo hace a su manera: ExtendedScreenHandlerFactory
	 * en Fabric, openMenu con buffer en NeoForge).
	 */
	public static BiConsumer<ServerPlayer, IncubatorBlockEntity> OPEN_MENU;

	private IncubatorMod() {
	}

	/** config/sf_cobblemon_incubator.json — claves "//..." son comentarios. */
	public static final class Config {
		private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
		private static Config instance = new Config();

		/** Velocidad de incubación respecto a llevar el huevo en el inventario (1.0 = igual). */
		public double speedMultiplier = 1.0;
		/** Si es false la incubadora no avanza los huevos (solo los guarda). */
		public boolean incubationEnabled = true;
		/** Huecos de cada nivel (la básica siempre tiene 3). */
		public Map<String, Integer> tierSlots = defaultTierSlots();
		/** Enseñar el sexo del huevo (se decide al meterlo en una incubadora). */
		public boolean revealEggGender = true;

		private static Map<String, Integer> defaultTierSlots() {
			Map<String, Integer> map = new java.util.LinkedHashMap<>();
			map.put("iron", Tier.IRON.defaultSlots);
			map.put("diamond", Tier.DIAMOND.defaultSlots);
			map.put("netherite", Tier.NETHERITE.defaultSlots);
			return map;
		}

		public static Config get() {
			return instance;
		}

		public static void load(Path configDir) {
			Path file = configDir.resolve(MOD_ID + ".json");
			JsonObject root = null;
			if (Files.exists(file)) {
				try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
					root = GSON.fromJson(reader, JsonObject.class);
				} catch (IOException | RuntimeException e) {
					LOGGER.error("No se pudo leer {}, valores por defecto", file, e);
				}
			}
			Config loaded = root == null ? null : GSON.fromJson(root, Config.class);
			instance = loaded != null ? loaded : new Config();
			if (!(instance.speedMultiplier > 0)) {
				instance.speedMultiplier = 1.0;
			}
			if (instance.tierSlots == null) {
				instance.tierSlots = defaultTierSlots();
			}
			defaultTierSlots().forEach(instance.tierSlots::putIfAbsent);
			// Se reescribe con las claves nuevas (las configs antiguas no tenían tierSlots ni revealEggGender).
			JsonObject out = new JsonObject();
			out.addProperty("//speedMultiplier", "Velocidad de incubación comparada con llevar el huevo encima (1.0 = igual, 2.0 = el doble de rápido).");
			out.addProperty("speedMultiplier", instance.speedMultiplier);
			out.addProperty("//incubationEnabled", "false = la incubadora solo guarda huevos, no los hace avanzar.");
			out.addProperty("incubationEnabled", instance.incubationEnabled);
			out.addProperty("//tierSlots", "Huecos de cada incubadora mejorada (1-" + MAX_SLOTS + "). La básica siempre tiene 3.");
			out.add("tierSlots", GSON.toJsonTree(instance.tierSlots));
			out.addProperty("//revealEggGender", "true = al meter un huevo en una incubadora se decide su sexo y se enseña (tooltip y pantalla).");
			out.addProperty("revealEggGender", instance.revealEggGender);
			try {
				Files.createDirectories(configDir);
				Files.writeString(file, GSON.toJson(out), StandardCharsets.UTF_8);
			} catch (IOException e) {
				LOGGER.error("No se pudo escribir {}", file, e);
			}
		}
	}
}
