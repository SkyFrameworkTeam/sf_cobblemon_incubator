package com.skyframework.incubator;

import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.pokemon.stats.Stat;
import com.cobblemon.mod.common.pokemon.IVs;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

import java.lang.reflect.Method;
import java.util.Map;

/**
 * Integración con los huevos de Cobbreeding sin depender de sus clases al compilar: los huevos son
 * ítems "cobbreeding:*" con data components propios (cobbreeding:timer = ticks que faltan,
 * cobbreeding:second = contador interno, cobbreeding:name = especie). Cobbreeding solo los avanza en
 * el inventario de un jugador (PokemonEgg#inventoryTick) y los eclosiona cuando timer <= 0; aquí los
 * avanzamos dentro del bloque y, al aceptar, entregamos el huevo con timer 0 para que sea el propio
 * Cobbreeding quien lo eclosione (eventos, Pokédex, formas... todo su camino oficial).
 */
public final class EggHelper {

	public static final String INFO_KEY = "sf_incubator";

	private static DataComponentType<Integer> timerType;
	private static DataComponentType<Integer> secondType;
	private static DataComponentType<String> nameType;
	private static Method extractProperties;
	private static boolean extractLookupDone;

	private EggHelper() {
	}

	@SuppressWarnings("unchecked")
	private static <T> DataComponentType<T> component(String path) {
		return (DataComponentType<T>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("cobbreeding", path));
	}

	private static DataComponentType<Integer> timer() {
		if (timerType == null) {
			timerType = component("timer");
		}
		return timerType;
	}

	private static DataComponentType<Integer> second() {
		if (secondType == null) {
			secondType = component("second");
		}
		return secondType;
	}

	private static DataComponentType<String> name() {
		if (nameType == null) {
			nameType = component("name");
		}
		return nameType;
	}

	public static boolean isEgg(ItemStack stack) {
		return !stack.isEmpty() && timer() != null
				&& "cobbreeding".equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())
				&& stack.has(timer());
	}

	/** Ticks que faltan (Cobbreeding usa 600 por defecto si falta el componente). */
	public static int getTimer(ItemStack stack) {
		Integer value = stack.get(timer());
		return value == null ? 600 : value;
	}

	public static void setTimer(ItemStack stack, int ticks) {
		stack.set(timer(), ticks);
	}

	public static boolean isReady(ItemStack stack) {
		return isEgg(stack) && getTimer(stack) <= 0;
	}

	public static String speciesName(ItemStack stack) {
		String raw = stack.get(name());
		return raw == null ? "" : raw;
	}

	/** Copia lista para dar al jugador: Cobbreeding la eclosiona en el siguiente tick del inventario. */
	public static ItemStack toHatchNow(ItemStack egg) {
		ItemStack copy = egg.copy();
		stripInfo(copy);
		setTimer(copy, 0);
		copy.set(second(), 20);
		return copy;
	}

	/**
	 * Guarda en custom_data del huevo un resumen del Pokémon que va a nacer (shiny, naturaleza,
	 * habilidad, IVs) para que la pantalla lo muestre: viaja al cliente con el propio ítem, sin
	 * paquetes extra. Se quita al sacar el huevo de la incubadora.
	 */
	public static void annotate(ItemStack egg) {
		CompoundTag info = new CompoundTag();
		PokemonProperties properties = extract(egg);
		if (properties != null) {
			info.putBoolean("shiny", Boolean.TRUE.equals(properties.getShiny()));
			if (properties.getNature() != null) {
				info.putString("nature", properties.getNature());
			}
			if (properties.getAbility() != null) {
				info.putString("ability", properties.getAbility());
			}
			IVs ivs = properties.getIvs();
			if (ivs != null) {
				int total = 0;
				int known = 0;
				for (Map.Entry<? extends Stat, ? extends Integer> entry : ivs) {
					total += entry.getValue();
					known++;
				}
				info.putInt("ivTotal", total);
				info.putInt("ivKnown", known);
			}
		}
		info.putBoolean("ready", true);
		CustomData.update(DataComponents.CUSTOM_DATA, egg, tag -> tag.put(INFO_KEY, info));
	}

	public static CompoundTag info(ItemStack egg) {
		CustomData data = egg.get(DataComponents.CUSTOM_DATA);
		return data == null ? new CompoundTag() : data.copyTag().getCompound(INFO_KEY);
	}

	public static void stripInfo(ItemStack egg) {
		CustomData data = egg.get(DataComponents.CUSTOM_DATA);
		if (data != null && data.contains(INFO_KEY)) {
			CompoundTag tag = data.copyTag();
			tag.remove(INFO_KEY);
			if (tag.isEmpty()) {
				egg.remove(DataComponents.CUSTOM_DATA);
			} else {
				egg.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
			}
		}
	}

	public enum HatchResult { HATCHED, NO_SPACE, FAILED }

	/**
	 * Eclosiona el huevo ya listo SIN pasar por el inventario, por el camino oficial de Cobbreeding
	 * ({@code PokemonEgg#resolveForm} + {@code PokemonEgg#hatchEgg}: eventos HATCH_EGG, Pokédex, Size Variations...).
	 * {@code hatchEgg} añade al equipo con {@code PlayerPartyStore#add}, que si el equipo está lleno lo manda al PC del
	 * jugador. Si tampoco hay sitio en el PC no se hace nada (NO_SPACE) y el huevo se queda donde está.
	 */
	public static HatchResult hatchToParty(ServerPlayer player, ItemStack egg) {
		PlayerPartyStore party = Cobblemon.INSTANCE.getStorage().getParty(player);
		boolean space = party.getFirstAvailablePosition() != null
				|| party.getOverflowPC(player.registryAccess()).getFirstAvailablePosition() != null;
		if (!space) {
			return HatchResult.NO_SPACE;
		}
		PokemonProperties properties = extract(egg);
		if (properties == null) {
			return HatchResult.FAILED;
		}
		try {
			Item item = egg.getItem();
			Method resolveForm = item.getClass().getDeclaredMethod("resolveForm", PokemonProperties.class);
			Method hatch = item.getClass().getDeclaredMethod("hatchEgg", Player.class, PokemonProperties.class);
			resolveForm.setAccessible(true);
			hatch.setAccessible(true);
			resolveForm.invoke(item, properties);
			hatch.invoke(item, player, properties);
			return HatchResult.HATCHED;
		} catch (ReflectiveOperationException | RuntimeException e) {
			IncubatorMod.LOGGER.error("No se pudo eclosionar el huevo con Cobbreeding", e);
			return HatchResult.FAILED;
		}
	}

	/** ludichat.cobbreeding.EggUtilities#extractProperties (descifra egg_info si hace falta). */
	static PokemonProperties extract(ItemStack egg) {
		if (!extractLookupDone) {
			extractLookupDone = true;
			try {
				extractProperties = Class.forName("ludichat.cobbreeding.EggUtilities").getMethod("extractProperties", ItemStack.class);
			} catch (ReflectiveOperationException | LinkageError e) {
				IncubatorMod.LOGGER.warn("No se encontró EggUtilities.extractProperties de Cobbreeding: no se mostrarán detalles del Pokémon", e);
			}
		}
		if (extractProperties == null) {
			return null;
		}
		try {
			return (PokemonProperties) extractProperties.invoke(null, egg);
		} catch (ReflectiveOperationException | RuntimeException e) {
			IncubatorMod.LOGGER.warn("No se pudo leer el contenido del huevo", e);
			return null;
		}
	}
}
