package com.skyframework.incubator.selftest;

import com.cobblemon.mod.common.Cobblemon;
import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore;
import com.cobblemon.mod.common.api.storage.pc.PCStore;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.mojang.authlib.GameProfile;
import com.skyframework.incubator.EggGender;
import com.skyframework.incubator.EggHelper;
import com.skyframework.incubator.IncubatorBlockEntity;
import com.skyframework.incubator.IncubatorMenu;
import com.skyframework.incubator.IncubatorMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Autoprueba SOLO de desarrollo (-Pselftest=true, -Dsfincubator.selftest=true en runServer) con Cobblemon y Cobbreeding
 * reales. Escribe "SFINCUBATOR SELFTEST n/m" en el log y para el servidor. Nunca va en el jar publicado.
 */
public final class IncubatorSelfTest {
	private static final List<String> failures = new ArrayList<>();
	private static int passed;

	private IncubatorSelfTest() {
	}

	public static boolean enabled() {
		return Boolean.getBoolean("sfincubator.selftest");
	}

	public static void run(MinecraftServer server, Function<String, ServerPlayer> fakePlayer) {
		ServerLevel level = server.overworld();
		BlockPos base = level.getSharedSpawnPos().above(40);
		test("capacidadesPorNivel", () -> capacities(level, base));
		test("compatibleConIncubadorasAntiguas", () -> legacyNbt(level, base.east(10)));
		test("huevosSobrantesNoSePierden", () -> overflow(level, base.east(14)));
		test("sexoSeDecideAlEntrar", () -> genderOnInsert(level, base.east(18)));
		test("especiesSinSexoYUnSoloSexo", () -> fixedGenders(level, base.east(22)));
		test("repartoSegunLaEspecie", () -> distribution(level, base.east(26)));
		test("recibirVaAlEquipoConEseSexo", () -> hatchToParty(level, base.east(30), fakePlayer.apply("sfinc_a")));
		test("equipoLlenoVaAlPCYPCLlenoSeQueda", () -> hatchToPc(level, base.east(34), fakePlayer.apply("sfinc_b")));
		test("descartarUnoYTodosPorSexo", () -> discard(level, base.east(38), fakePlayer.apply("sfinc_c")));
		test("paginas", () -> pages(level, base.east(42), fakePlayer.apply("sfinc_d")));
		IncubatorMod.LOGGER.info("SFINCUBATOR SELFTEST {}/{} {}", passed, passed + failures.size(), failures.isEmpty() ? "OK" : "FALLOS " + failures);
		server.halt(false);
	}

	private static void test(String name, Runnable body) {
		try {
			body.run();
			passed++;
			IncubatorMod.LOGGER.info("SFINCUBATOR SELFTEST ok   {}", name);
		} catch (Throwable t) {
			failures.add(name);
			IncubatorMod.LOGGER.error("SFINCUBATOR SELFTEST FALLO {}: {}", name, t.toString(), t);
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	// --- casos ---------------------------------------------------------------------------------------

	private static void capacities(ServerLevel level, BlockPos pos) {
		int[] expected = {3, 6, 12, 18};
		IncubatorMod.Tier[] tiers = IncubatorMod.Tier.values();
		for (int i = 0; i < tiers.length; i++) {
			IncubatorBlockEntity be = place(level, pos.east(i * 2), tiers[i]);
			check(be.getContainerSize() == expected[i], tiers[i] + ": esperaba " + expected[i] + " huecos, hay " + be.getContainerSize());
		}
	}

	/** NBT tal como lo guardaba la 1.0.x (lista Items con Slot 0-2): carga igual en la básica. */
	private static void legacyNbt(ServerLevel level, BlockPos pos) {
		IncubatorBlockEntity be = place(level, pos, IncubatorMod.Tier.BASIC);
		NonNullList<ItemStack> old = NonNullList.withSize(3, ItemStack.EMPTY);
		old.set(0, egg("pikachu", 500));
		old.set(2, egg("eevee", 0));
		CompoundTag tag = new CompoundTag();
		ContainerHelper.saveAllItems(tag, old, level.registryAccess());
		be.loadCustomOnly(tag, level.registryAccess());
		check(EggHelper.speciesName(be.getItem(0)).toLowerCase().contains("pikachu"), "hueco 0 perdido");
		check(EggHelper.isReady(be.getItem(2)), "hueco 2 perdido");
	}

	/** Si la config deja menos huecos que huevos guardados, los sobrantes se sueltan (no desaparecen). */
	private static void overflow(ServerLevel level, BlockPos pos) {
		IncubatorBlockEntity be = place(level, pos, IncubatorMod.Tier.IRON); // 6 huecos
		NonNullList<ItemStack> saved = NonNullList.withSize(18, ItemStack.EMPTY);
		saved.set(1, egg("pikachu", 100));
		saved.set(15, egg("eevee", 100)); // hueco que una iron no tiene
		CompoundTag tag = new CompoundTag();
		ContainerHelper.saveAllItems(tag, saved, level.registryAccess());
		be.loadCustomOnly(tag, level.registryAccess());
		check(EggHelper.isEgg(be.getItem(1)), "el huevo del hueco 1 debe seguir");
		CompoundTag again = be.saveCustomOnly(level.registryAccess());
		check(again.getList("Items", 10).size() == 2, "el sobrante debe seguir guardado hasta soltarse");
		for (int i = 0; i < 25; i++) {
			IncubatorBlockEntity.serverTick(level, pos, level.getBlockState(pos), be);
		}
		List<ItemEntity> ground = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3));
		check(ground.size() == 1 && EggHelper.isEgg(ground.get(0).getItem()), "el sobrante debe caer al suelo, hay " + ground.size());
		ground.forEach(ItemEntity::discard);
	}

	private static void genderOnInsert(ServerLevel level, BlockPos pos) {
		IncubatorBlockEntity be = place(level, pos, IncubatorMod.Tier.BASIC);
		ItemStack egg = egg("eevee", 300);
		check(EggGender.revealed(egg).isEmpty(), "un huevo nuevo de Cobbreeding no debe tener sexo");
		be.setItem(0, egg);
		String gender = EggGender.revealed(be.getItem(0));
		check(gender.equals(EggGender.MALE) || gender.equals(EggGender.FEMALE), "eevee debe salir macho o hembra, salio '" + gender + "'");
		// Lo que se enseña es lo que va a nacer: se vuelve a leer de las propiedades (descifradas) del huevo.
		PokemonProperties properties = extract(be.getItem(0));
		check(properties != null && properties.getGender() != null && properties.getGender().name().equalsIgnoreCase(gender),
				"las propiedades del huevo deben llevar el mismo sexo");
		// Sacarlo y volver a meterlo no lo cambia.
		ItemStack out = be.removeItem(0, 1);
		be.setItem(1, out);
		check(gender.equals(EggGender.revealed(be.getItem(1))), "el sexo no debe cambiar al moverlo");
		IncubatorMod.LOGGER.info("SFINCUBATOR SELFTEST huevo eevee: sexo={}, cifrado={}", gender, isEncrypted(be.getItem(1)));
	}

	private static void fixedGenders(ServerLevel level, BlockPos pos) {
		IncubatorBlockEntity be = place(level, pos, IncubatorMod.Tier.BASIC);
		for (int i = 0; i < 5; i++) {
			be.setItem(0, egg("magnemite", 300));
			check(EggGender.GENDERLESS.equals(EggGender.revealed(be.getItem(0))), "magnemite no tiene sexo");
			be.setItem(1, egg("tauros", 300));
			check(EggGender.MALE.equals(EggGender.revealed(be.getItem(1))), "tauros siempre es macho");
			be.setItem(2, egg("chansey", 300));
			check(EggGender.FEMALE.equals(EggGender.revealed(be.getItem(2))), "chansey siempre es hembra");
		}
	}

	/** Eevee es 87,5 % macho: con 400 huevos, los machos deben estar cerca de 350. */
	private static void distribution(ServerLevel level, BlockPos pos) {
		IncubatorBlockEntity be = place(level, pos, IncubatorMod.Tier.BASIC);
		int males = 0;
		for (int i = 0; i < 400; i++) {
			be.setItem(0, egg("eevee", 300));
			if (EggGender.MALE.equals(EggGender.revealed(be.getItem(0)))) {
				males++;
			}
		}
		IncubatorMod.LOGGER.info("SFINCUBATOR SELFTEST reparto eevee: {} machos de 400 (esperado ~350)", males);
		check(males > 320 && males < 380, "reparto anomalo: " + males + " machos de 400");
	}

	private static void hatchToParty(ServerLevel level, BlockPos pos, ServerPlayer player) {
		PlayerPartyStore party = party(player);
		clear(party);
		IncubatorBlockEntity be = place(level, pos, IncubatorMod.Tier.BASIC);
		be.setItem(0, egg("eevee", 0));
		String gender = EggGender.revealed(be.getItem(0));
		IncubatorMenu menu = new IncubatorMenu(1, player.getInventory(), be, be.getContainerSize());
		check(menu.clickMenuButton(player, IncubatorMenu.ACCEPT), "recibir debe funcionar");
		check(be.getItem(0).isEmpty(), "el huevo debe salir de la incubadora");
		Pokemon born = party.get(0);
		check(born != null && born.getSpecies().getName().equalsIgnoreCase("eevee"), "debe nacer un eevee en el equipo");
		check(born.getGender().name().equalsIgnoreCase(gender), "debe nacer con el sexo enseñado (" + gender + "), nacio " + born.getGender());
		check(player.getInventory().items.stream().noneMatch(EggHelper::isEgg), "no debe pasar por el inventario");
	}

	private static void hatchToPc(ServerLevel level, BlockPos pos, ServerPlayer player) {
		PlayerPartyStore party = party(player);
		clear(party);
		for (int i = 0; i < 6; i++) {
			party.add(PokemonProperties.Companion.parse("magikarp level=1").create());
		}
		PCStore pc = party.getOverflowPC(player.registryAccess());
		clear(pc);
		IncubatorBlockEntity be = place(level, pos, IncubatorMod.Tier.BASIC);
		be.setItem(0, egg("eevee", 0));
		IncubatorMenu menu = new IncubatorMenu(2, player.getInventory(), be, be.getContainerSize());
		check(menu.clickMenuButton(player, IncubatorMenu.ACCEPT), "con el equipo lleno debe ir al PC");
		check(be.getItem(0).isEmpty(), "el huevo debe salir");
		check(count(pc) == 1 && pc.iterator().next().getSpecies().getName().equalsIgnoreCase("eevee"), "el eevee debe estar en el PC");
		// PC lleno: no se hace nada y el huevo se queda.
		while (pc.getFirstAvailablePosition() != null) {
			pc.add(PokemonProperties.Companion.parse("magikarp level=1").create());
		}
		be.setItem(0, egg("pikachu", 0));
		check(!menu.clickMenuButton(player, IncubatorMenu.ACCEPT), "con equipo y PC llenos no debe eclosionar");
		check(EggHelper.isEgg(be.getItem(0)), "el huevo debe quedarse en la incubadora");
		IncubatorMod.LOGGER.info("SFINCUBATOR SELFTEST PC lleno con {} Pokémon", count(pc));
		clear(pc);
		clear(party);
	}

	private static void discard(ServerLevel level, BlockPos pos, ServerPlayer player) {
		IncubatorBlockEntity be = place(level, pos, IncubatorMod.Tier.DIAMOND); // 12 huecos
		for (int i = 0; i < 12; i++) {
			be.setItem(i, egg(i % 3 == 0 ? "tauros" : "chansey", 300)); // 4 machos, 8 hembras
		}
		IncubatorMenu menu = new IncubatorMenu(3, player.getInventory(), be, be.getContainerSize());
		check(menu.males() == 4 && menu.females() == 8, "contadores: " + menu.males() + " machos, " + menu.females() + " hembras");
		check(menu.clickMenuButton(player, IncubatorMenu.DISCARD + 1), "descartar uno (sin estar listo)");
		check(be.getItem(1).isEmpty(), "el huevo 1 debe desaparecer");
		check(menu.clickMenuButton(player, IncubatorMenu.DISCARD_MALES), "descartar todos los machos");
		int left = 0;
		for (int i = 0; i < 12; i++) {
			if (EggHelper.isEgg(be.getItem(i))) {
				left++;
				check(EggGender.FEMALE.equals(EggGender.revealed(be.getItem(i))), "solo deben quedar hembras");
			}
		}
		check(left == 7 && menu.males() == 0 && menu.females() == 7, "quedan " + left + " (esperaba 7 hembras)");
		check(!menu.clickMenuButton(player, IncubatorMenu.DISCARD_MALES), "sin machos no hace nada");
	}

	private static void pages(ServerLevel level, BlockPos pos, ServerPlayer player) {
		IncubatorBlockEntity be = place(level, pos, IncubatorMod.Tier.NETHERITE); // 18 huecos, 3 páginas
		be.setItem(7, egg("pikachu", 300));
		IncubatorMenu menu = new IncubatorMenu(4, player.getInventory(), be, be.getContainerSize());
		check(menu.rows() == 6 && menu.pages() == 3, "netherita: 6 filas y 3 paginas");
		check(menu.egg(1).isEmpty(), "pagina 1, fila 1 = hueco 1 (vacio)");
		menu.clickMenuButton(player, IncubatorMenu.NEXT);
		check(menu.page() == 1 && EggHelper.isEgg(menu.egg(1)), "pagina 2, fila 1 = hueco 7");
		check(EggHelper.isEgg(menu.slots.get(1).getItem()), "la ranura visible 1 apunta al hueco 7");
		menu.clickMenuButton(player, IncubatorMenu.NEXT);
		menu.clickMenuButton(player, IncubatorMenu.NEXT);
		check(menu.page() == 2, "no pasa de la ultima pagina");
	}

	// --- ayudas --------------------------------------------------------------------------------------

	private static IncubatorBlockEntity place(ServerLevel level, BlockPos pos, IncubatorMod.Tier tier) {
		level.setBlockAndUpdate(pos, IncubatorMod.BLOCKS.get(tier).defaultBlockState());
		return (IncubatorBlockEntity) level.getBlockEntity(pos);
	}

	private static ItemStack egg(String props, int timer) {
		try {
			var method = Class.forName("ludichat.cobbreeding.EggUtilities").getMethod("getEggFromPokemonProperties", PokemonProperties.class, Integer.class);
			return (ItemStack) method.invoke(null, PokemonProperties.Companion.parse(props), timer);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static PokemonProperties extract(ItemStack egg) {
		try {
			return (PokemonProperties) Class.forName("ludichat.cobbreeding.EggUtilities").getMethod("extractProperties", ItemStack.class).invoke(null, egg);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static boolean isEncrypted(ItemStack egg) {
		var type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(ResourceLocation.fromNamespaceAndPath("cobbreeding", "egg_info"));
		return type != null && egg.has(type);
	}

	private static PlayerPartyStore party(ServerPlayer player) {
		return Cobblemon.INSTANCE.getStorage().getParty(player);
	}

	private static void clear(PlayerPartyStore party) {
		List<Pokemon> all = new ArrayList<>();
		party.forEach(all::add);
		all.forEach(party::remove);
	}

	private static int count(PCStore pc) {
		int n = 0;
		for (Pokemon ignored : pc) {
			n++;
		}
		return n;
	}

	private static void clear(PCStore pc) {
		List<Pokemon> all = new ArrayList<>();
		pc.forEach(all::add);
		all.forEach(pc::remove);
	}

	static GameProfile profile(String name) {
		return new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name);
	}
}
