package com.skyframework.incubator;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Menú de la incubadora: hasta {@link #PAGE_ROWS} filas de huevo por página + inventario. Con más huecos que filas se
 * pasa de página: las ranuras visibles apuntan al hueco {@code página * PAGE_ROWS + fila} (vista {@link PageView}).
 * Botones con el paquete vanilla de botón de menú (clickMenuButton), sin red propia; las confirmaciones las hace la
 * pantalla (doble clic). Ids: {@link #ACCEPT} + fila, {@link #DISCARD} + fila, {@link #PREV}, {@link #NEXT},
 * {@link #DISCARD_MALES}, {@link #DISCARD_FEMALES}.
 */
public class IncubatorMenu extends AbstractContainerMenu {

	public static final int EGG_X = 26;
	public static final int EGG_Y = 18;
	/** 18 px como la cuadricula de un cofre: con 6 filas el panel mide 238 y cabe en una ventana de 240 de alto. */
	public static final int ROW_H = 18;
	public static final int PAGE_ROWS = 6;

	public static final int ACCEPT = 0;
	public static final int DISCARD = 10;
	public static final int PREV = 20;
	public static final int NEXT = 21;
	public static final int DISCARD_MALES = 30;
	public static final int DISCARD_FEMALES = 31;

	private final Container container;
	/** true = contenedor real de la incubadora (indexado por hueco); false = espejo del cliente (indexado por fila). */
	private final boolean serverSide;
	private final int capacity;
	private final int rows;
	/** 0 = página, 1 = machos, 2 = hembras (en toda la incubadora, no solo en la página). */
	private final ContainerData data;

	/**
	 * Cliente: el número de huecos llega en los datos de apertura. El contenedor del cliente va por FILA visible (es lo
	 * que sincroniza vanilla), no por hueco real.
	 */
	public IncubatorMenu(int containerId, Inventory inventory, int capacity) {
		this(containerId, inventory, new SimpleContainer(Math.min(Math.max(1, capacity), PAGE_ROWS)), Math.max(1, capacity));
	}

	public IncubatorMenu(int containerId, Inventory inventory, Container container, int capacity) {
		super(IncubatorMod.INCUBATOR_MENU, containerId);
		this.serverSide = container instanceof IncubatorBlockEntity;
		checkContainerSize(container, serverSide ? capacity : Math.min(capacity, PAGE_ROWS));
		this.container = container;
		this.capacity = capacity;
		this.rows = Math.min(capacity, PAGE_ROWS);
		this.data = serverSide ? new ServerData() : new net.minecraft.world.inventory.SimpleContainerData(3);
		container.startOpen(inventory.player);
		PageView view = new PageView();
		for (int i = 0; i < rows; i++) {
			addSlot(new Slot(view, i, EGG_X, EGG_Y + i * ROW_H) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return EggHelper.isEgg(stack);
				}

				@Override
				public int getMaxStackSize() {
					return 1;
				}
			});
		}
		int invTop = inventoryTop(rows);
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, invTop + row * 18));
			}
		}
		for (int col = 0; col < 9; col++) {
			addSlot(new Slot(inventory, col, 8 + col * 18, invTop + 58));
		}
		addDataSlots(data);
	}

	/** Y del inventario: filas de huevo + fila de descarte masivo + título. */
	public static int inventoryTop(int rows) {
		return EGG_Y + rows * ROW_H + 18 + 12;
	}

	public int capacity() {
		return capacity;
	}

	public int rows() {
		return rows;
	}

	public int page() {
		return data.get(0);
	}

	public int pages() {
		return (capacity + PAGE_ROWS - 1) / PAGE_ROWS;
	}

	public int males() {
		return data.get(1);
	}

	public int females() {
		return data.get(2);
	}

	/** Huevo de la fila visible {@code row} (o vacío si la página no llega a esa fila). */
	public ItemStack egg(int row) {
		if (!rowExists(row)) {
			return ItemStack.EMPTY;
		}
		return serverSide ? container.getItem(page() * PAGE_ROWS + row) : container.getItem(row);
	}

	/** La fila existe en esta página (la última página puede tener menos). */
	public boolean rowExists(int row) {
		return row < rows && page() * PAGE_ROWS + row < capacity;
	}

	@Override
	public boolean clickMenuButton(Player player, int id) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return false;
		}
		boolean done;
		if (id == PREV || id == NEXT) {
			int next = Math.max(0, Math.min(pages() - 1, page() + (id == NEXT ? 1 : -1)));
			((ServerData) data).page = next;
			done = true;
		} else if (id == DISCARD_MALES || id == DISCARD_FEMALES) {
			done = discardAll(serverPlayer, id == DISCARD_MALES ? EggGender.MALE : EggGender.FEMALE);
		} else if (id >= DISCARD && id < DISCARD + PAGE_ROWS) {
			done = discard(serverPlayer, id - DISCARD);
		} else if (id >= ACCEPT && id < ACCEPT + PAGE_ROWS) {
			done = accept(serverPlayer, id - ACCEPT);
		} else {
			return false;
		}
		if (done) {
			container.setChanged();
			broadcastChanges();
		}
		return done;
	}

	private int index(int row) {
		return page() * PAGE_ROWS + row;
	}

	/** Recibir: nace directamente en el equipo, o en el PC si el equipo está lleno. Sin sitio en ninguno, no se toca. */
	private boolean accept(ServerPlayer player, int row) {
		if (!rowExists(row)) {
			return false;
		}
		ItemStack egg = container.getItem(index(row));
		if (!EggHelper.isReady(egg)) {
			return false;
		}
		switch (EggHelper.hatchToParty(player, egg)) {
			case HATCHED -> {
				container.setItem(index(row), ItemStack.EMPTY);
				player.displayClientMessage(Component.translatable("sf_cobblemon_incubator.msg.accepted"), true);
				return true;
			}
			case NO_SPACE -> {
				player.displayClientMessage(Component.translatable("sf_cobblemon_incubator.msg.no_space"), false);
				return false;
			}
			default -> {
				player.displayClientMessage(Component.translatable("sf_cobblemon_incubator.msg.failed"), true);
				return false;
			}
		}
	}

	/** Descartar un huevo (en cualquier momento; la pantalla pide confirmación). */
	private boolean discard(ServerPlayer player, int row) {
		if (!rowExists(row) || !EggHelper.isEgg(container.getItem(index(row)))) {
			return false;
		}
		container.setItem(index(row), ItemStack.EMPTY);
		player.displayClientMessage(Component.translatable("sf_cobblemon_incubator.msg.rejected"), true);
		return true;
	}

	/** Descartar todos los huevos (de todas las páginas) con ese sexo visible. */
	private boolean discardAll(ServerPlayer player, String gender) {
		int count = 0;
		for (int i = 0; i < capacity; i++) {
			ItemStack egg = container.getItem(i);
			if (EggHelper.isEgg(egg) && gender.equals(EggGender.revealed(egg))) {
				container.setItem(i, ItemStack.EMPTY);
				count++;
			}
		}
		if (count == 0) {
			return false;
		}
		player.displayClientMessage(Component.translatable("sf_cobblemon_incubator.msg.discarded_many", count), true);
		return true;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		ItemStack original = stack.copy();
		if (index < rows) {
			EggHelper.stripInfo(stack);
			if (!moveItemStackTo(stack, rows, slots.size(), true)) {
				return ItemStack.EMPTY;
			}
		} else if (!EggHelper.isEgg(stack) || !moveToFreeEggSlot(stack)) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) {
			slot.setByPlayer(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return original;
	}

	/** Mayús+clic desde el inventario: al primer hueco libre de CUALQUIER página. */
	private boolean moveToFreeEggSlot(ItemStack stack) {
		// En el cliente el espejo solo tiene las filas visibles: allí se predice sobre ellas y el servidor corrige.
		for (int i = 0; i < container.getContainerSize(); i++) {
			if (container.getItem(i).isEmpty()) {
				container.setItem(i, stack.split(1));
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean stillValid(Player player) {
		return container.stillValid(player);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		container.stopOpen(player);
	}

	/** Datos del servidor: la página la cambian los botones, los contadores se calculan al vuelo. */
	private final class ServerData implements ContainerData {
		int page;

		@Override
		public int get(int index) {
			return switch (index) {
				case 0 -> page;
				case 1 -> countGender(EggGender.MALE);
				case 2 -> countGender(EggGender.FEMALE);
				default -> 0;
			};
		}

		@Override
		public void set(int index, int value) {
			if (index == 0) {
				page = value;
			}
		}

		@Override
		public int getCount() {
			return 3;
		}

		private int countGender(String gender) {
			int count = 0;
			for (int i = 0; i < capacity; i++) {
				ItemStack egg = container.getItem(i);
				if (EggHelper.isEgg(egg) && gender.equals(EggGender.revealed(egg))) {
					count++;
				}
			}
			return count;
		}
	}

	/** Las ranuras visibles: fila i -> hueco página * PAGE_ROWS + i de la incubadora. */
	private final class PageView implements Container {
		private int map(int row) {
			if (!serverSide) {
				return row < rows ? row : -1;
			}
			int index = page() * PAGE_ROWS + row;
			return index < capacity ? index : -1;
		}

		@Override
		public int getContainerSize() {
			return rows;
		}

		@Override
		public boolean isEmpty() {
			for (int i = 0; i < rows; i++) {
				if (!getItem(i).isEmpty()) {
					return false;
				}
			}
			return true;
		}

		@Override
		public ItemStack getItem(int row) {
			int index = map(row);
			return index < 0 ? ItemStack.EMPTY : container.getItem(index);
		}

		@Override
		public ItemStack removeItem(int row, int amount) {
			int index = map(row);
			return index < 0 ? ItemStack.EMPTY : container.removeItem(index, amount);
		}

		@Override
		public ItemStack removeItemNoUpdate(int row) {
			int index = map(row);
			return index < 0 ? ItemStack.EMPTY : container.removeItemNoUpdate(index);
		}

		@Override
		public void setItem(int row, ItemStack stack) {
			int index = map(row);
			if (index >= 0) {
				container.setItem(index, stack);
			}
		}

		@Override
		public int getMaxStackSize() {
			return 1;
		}

		@Override
		public boolean canPlaceItem(int row, ItemStack stack) {
			return map(row) >= 0 && EggHelper.isEgg(stack);
		}

		@Override
		public void setChanged() {
			container.setChanged();
		}

		@Override
		public boolean stillValid(Player player) {
			return container.stillValid(player);
		}

		@Override
		public void clearContent() {
		}
	}
}
