package com.skyframework.incubator;

import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.FormData;
import com.cobblemon.mod.common.pokemon.Gender;
import com.cobblemon.mod.common.pokemon.Species;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Sexo del Pokémon de un huevo de Cobbreeding.
 *
 * <p>Cobbreeding NO guarda el sexo en el huevo: lo decide Cobblemon al azar al eclosionar ({@code PokemonProperties.create}).
 * Para poder verlo antes, se decide aquí la primera vez que el huevo entra en una incubadora, con la proporción
 * macho/hembra de la especie (o de su forma), y se escribe en las propiedades del huevo ({@code gender=...}): al eclosionar,
 * Cobblemon respeta ese valor. Es tan aleatorio como antes, solo que se decide antes.
 *
 * <p>Las propiedades van en {@code cobbreeding:pokemon_properties} (texto) o cifradas en {@code cobbreeding:egg_info}
 * (AES con la clave del servidor): se reescriben por el mismo camino de Cobbreeding ({@code EggUtilities.encrypt}).
 * El cliente no puede descifrar el huevo, así que el resultado se copia también, sin cifrar, en custom_data
 * ({@link #KEY}) para el tooltip y la pantalla. Solo el sexo: nada de IVs ni naturaleza.
 */
public final class EggGender {
	public static final String KEY = "sf_incubator_gender";
	public static final String MALE = "male";
	public static final String FEMALE = "female";
	public static final String GENDERLESS = "genderless";

	private static Method encrypt;
	private static boolean encryptLookupDone;

	private EggGender() {
	}

	@SuppressWarnings("unchecked")
	private static DataComponentType<String> component(String path) {
		return (DataComponentType<String>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("cobbreeding", path));
	}

	/** Sexo visible (custom_data), o "" si no se ha decidido / no se revela. Funciona en el cliente. */
	public static String revealed(ItemStack egg) {
		CustomData data = egg.get(DataComponents.CUSTOM_DATA);
		return data == null ? "" : data.copyTag().getString(KEY);
	}

	/**
	 * Solo servidor. Si el huevo aún no tiene sexo, lo decide y lo escribe en sus propiedades; luego, si la config lo
	 * permite, lo deja visible. Devuelve true si ha cambiado el huevo.
	 */
	public static boolean ensure(ItemStack egg, RandomSource random) {
		if (!EggHelper.isEgg(egg)) {
			return false;
		}
		boolean reveal = IncubatorMod.Config.get().revealEggGender;
		String shown = revealed(egg);
		if (!shown.isEmpty() && reveal) {
			return false;
		}
		PokemonProperties properties = EggHelper.extract(egg);
		if (properties == null) {
			return false;
		}
		boolean changed = false;
		Gender gender = properties.getGender();
		if (gender == null) {
			gender = roll(properties, random);
			if (gender == null) {
				return false; // especie desconocida: que lo decida Cobblemon al nacer, como siempre
			}
			properties.setGender(gender);
			if (!write(egg, properties)) {
				return false;
			}
			// Comprobacion: se vuelve a leer del huevo (descifrando si hace falta) antes de enseñarlo.
			PokemonProperties check = EggHelper.extract(egg);
			if (check == null || check.getGender() != gender) {
				IncubatorMod.LOGGER.warn("No se pudo fijar el sexo del huevo {}", EggHelper.speciesName(egg));
				return true;
			}
			changed = true;
		}
		if (reveal) {
			String name = gender.name().toLowerCase(Locale.ROOT);
			CustomData.update(DataComponents.CUSTOM_DATA, egg, tag -> tag.putString(KEY, name));
			changed = true;
		} else if (!shown.isEmpty()) {
			CustomData.update(DataComponents.CUSTOM_DATA, egg, tag -> tag.remove(KEY));
			changed = true;
		}
		return changed;
	}

	/** Proporcion de la forma (si el huevo indica una) o de la especie. -1 = sin sexo. */
	private static Gender roll(PokemonProperties properties, RandomSource random) {
		String speciesName = properties.getSpecies();
		Species species = speciesName == null ? null : PokemonSpecies.getByName(speciesName.toLowerCase(Locale.ROOT));
		if (species == null) {
			return null;
		}
		float maleRatio = species.getMaleRatio();
		String form = properties.getForm();
		if (form != null && !form.isBlank()) {
			FormData data = species.getFormByName(form);
			if (data != null) {
				maleRatio = data.getMaleRatio();
			}
		}
		if (maleRatio < 0) {
			return Gender.GENDERLESS;
		}
		return random.nextFloat() < maleRatio ? Gender.MALE : Gender.FEMALE;
	}

	/** Reescribe las propiedades del huevo en el mismo componente donde estaban. */
	private static boolean write(ItemStack egg, PokemonProperties properties) {
		DataComponentType<String> plain = component("pokemon_properties");
		DataComponentType<String> encrypted = component("egg_info");
		if (plain != null && egg.has(plain)) {
			egg.set(plain, properties.asString(" "));
			return true;
		}
		if (encrypted != null && egg.has(encrypted)) {
			String value = encrypt(properties);
			if (value == null) {
				return false;
			}
			egg.set(encrypted, value);
			return true;
		}
		return false;
	}

	/** ludichat.cobbreeding.EggUtilities#encrypt (la misma clave con la que Cobbreeding descifra). */
	private static String encrypt(PokemonProperties properties) {
		if (!encryptLookupDone) {
			encryptLookupDone = true;
			try {
				encrypt = Class.forName("ludichat.cobbreeding.EggUtilities").getMethod("encrypt", PokemonProperties.class);
			} catch (ReflectiveOperationException | LinkageError e) {
				IncubatorMod.LOGGER.warn("No se encontró EggUtilities.encrypt de Cobbreeding: no se fijará el sexo de huevos cifrados", e);
			}
		}
		if (encrypt == null) {
			return null;
		}
		try {
			return (String) encrypt.invoke(null, properties);
		} catch (ReflectiveOperationException | RuntimeException e) {
			IncubatorMod.LOGGER.warn("No se pudo cifrar el huevo", e);
			return null;
		}
	}

	/** Etiqueta para tooltips / pantalla: "♂" azul, "♀" rosa, "⚲" gris. */
	public static int color(String gender) {
		return switch (gender) {
			case MALE -> 0xFF3A7BD5;
			case FEMALE -> 0xFFE0559A;
			default -> 0xFF808080;
		};
	}

	public static String symbol(String gender) {
		return switch (gender) {
			case MALE -> "♂";
			case FEMALE -> "♀";
			case GENDERLESS -> "⚲";
			default -> "";
		};
	}

	/** Para comprobaciones: true si el huevo lleva el sexo visible. */
	public static boolean hasRevealed(ItemStack egg) {
		CompoundTag tag = egg.has(DataComponents.CUSTOM_DATA) ? egg.get(DataComponents.CUSTOM_DATA).copyTag() : new CompoundTag();
		return tag.contains(KEY);
	}
}
