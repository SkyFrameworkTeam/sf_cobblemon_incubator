package com.skyframework.incubator;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Huecos para huevos (3 la básica; los niveles mejorados, lo que diga la config). Cada segundo resta tiempo a los huevos
 * (como si los llevaras encima). Guardado: la lista "Items" de vanilla con el número de hueco, igual que antes.
 */
public class IncubatorBlockEntity extends BlockEntity implements Container, MenuProvider {

	/** Huecos de la incubadora básica (la de siempre). */
	public static final int SLOTS = 3;

	private final int capacity;
	private final NonNullList<ItemStack> items;
	/** Huevos de huecos que ya no existen (la config bajó los huecos): se sueltan en el siguiente tick, nunca se pierden. */
	private final java.util.List<ItemStack> overflow = new java.util.ArrayList<>();
	private int tickCounter;

	public IncubatorBlockEntity(BlockPos pos, BlockState state) {
		super(IncubatorMod.INCUBATOR_BE, pos, state);
		this.capacity = state.getBlock() instanceof IncubatorBlock block ? block.tier().slots() : SLOTS;
		this.items = NonNullList.withSize(capacity, ItemStack.EMPTY);
	}

	public IncubatorMod.Tier tier() {
		return getBlockState().getBlock() instanceof IncubatorBlock block ? block.tier() : IncubatorMod.Tier.BASIC;
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, IncubatorBlockEntity incubator) {
		if (++incubator.tickCounter < 20) {
			return;
		}
		incubator.tickCounter = 0;
		if (!incubator.overflow.isEmpty()) {
			for (ItemStack egg : incubator.overflow) {
				net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, egg);
			}
			incubator.overflow.clear();
			incubator.setChanged();
		}
		boolean genders = false;
		for (ItemStack egg : incubator.items) {
			genders |= EggGender.ensure(egg, level.getRandom()); // huevos que ya estaban dentro antes de esta versión
		}
		if (genders) {
			incubator.setChanged();
		}
		IncubatorMod.Config config = IncubatorMod.Config.get();
		if (!config.incubationEnabled) {
			return;
		}
		int step = Math.max(1, (int) Math.round(20 * config.speedMultiplier));
		boolean changed = false;
		for (ItemStack egg : incubator.items) {
			if (!EggHelper.isEgg(egg)) {
				continue;
			}
			int timer = EggHelper.getTimer(egg);
			if (timer > 0) {
				int next = Math.max(0, timer - step);
				EggHelper.setTimer(egg, next);
				if (next == 0) {
					EggHelper.annotate(egg);
				}
				changed = true;
			} else if (EggHelper.info(egg).isEmpty()) {
				// Huevo que ya entró listo (p. ej. timer 0 desde otro sitio).
				EggHelper.annotate(egg);
				changed = true;
			}
		}
		if (changed) {
			incubator.setChanged();
		}
	}

	// --- Container ---

	@Override
	public int getContainerSize() {
		return capacity;
	}

	@Override
	public boolean isEmpty() {
		return items.stream().allMatch(ItemStack::isEmpty);
	}

	@Override
	public ItemStack getItem(int slot) {
		return items.get(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int amount) {
		ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
		if (!removed.isEmpty()) {
			EggHelper.stripInfo(removed);
			setChanged();
		}
		return removed;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		ItemStack removed = ContainerHelper.takeItem(items, slot);
		EggHelper.stripInfo(removed);
		return removed;
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		if (level != null && !level.isClientSide) {
			EggGender.ensure(stack, level.getRandom()); // se decide al entrar el huevo
		}
		items.set(slot, stack);
		if (stack.getCount() > getMaxStackSize()) {
			stack.setCount(getMaxStackSize());
		}
		setChanged();
	}

	@Override
	public int getMaxStackSize() {
		return 1;
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return EggHelper.isEgg(stack);
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player);
	}

	@Override
	public void clearContent() {
		items.clear();
	}

	/** Huevos tal cual para soltarlos al romper el bloque (sin nuestra anotación). */
	public NonNullList<ItemStack> dropsOnBreak() {
		NonNullList<ItemStack> drops = NonNullList.create();
		for (ItemStack egg : items) {
			if (!egg.isEmpty()) {
				ItemStack copy = egg.copy();
				EggHelper.stripInfo(copy);
				drops.add(copy);
			}
		}
		drops.addAll(overflow);
		return drops;
	}

	// --- Guardado ---

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		items.clear();
		overflow.clear();
		// Se lee con el máximo de huecos: si la config tiene ahora menos, los huevos sobrantes no se pierden.
		NonNullList<ItemStack> all = NonNullList.withSize(IncubatorMod.MAX_SLOTS, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(tag, all, registries);
		for (int i = 0; i < all.size(); i++) {
			if (i < capacity) {
				items.set(i, all.get(i));
			} else if (!all.get(i).isEmpty()) {
				overflow.add(all.get(i));
			}
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		NonNullList<ItemStack> all = NonNullList.withSize(capacity + overflow.size(), ItemStack.EMPTY);
		for (int i = 0; i < capacity; i++) {
			all.set(i, items.get(i));
		}
		for (int i = 0; i < overflow.size(); i++) {
			all.set(capacity + i, overflow.get(i)); // aún sin soltar: se guardan detrás para no perderlos
		}
		ContainerHelper.saveAllItems(tag, all, registries);
	}

	// --- Menú ---

	@Override
	public Component getDisplayName() {
		return Component.translatable("block.sf_cobblemon_incubator." + tier().id);
	}

	@Override
	public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		return new IncubatorMenu(containerId, inventory, this, capacity);
	}
}
