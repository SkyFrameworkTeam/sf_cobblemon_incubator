package com.skyframework.incubator;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;

public class IncubatorFabric implements ModInitializer {
	@Override
	public void onInitialize() {
		IncubatorMod.Config.load(FabricLoader.getInstance().getConfigDir());
		for (IncubatorMod.Tier tier : IncubatorMod.Tier.values()) {
			ResourceLocation id = ResourceLocation.fromNamespaceAndPath(IncubatorMod.MOD_ID, tier.id);
			Block block = Registry.register(BuiltInRegistries.BLOCK, id, new IncubatorBlock(IncubatorBlockProps.create(tier), tier));
			Item.Properties properties = new Item.Properties();
			if (tier == IncubatorMod.Tier.NETHERITE) {
				properties.fireResistant().rarity(Rarity.EPIC);
			}
			Item item = Registry.register(BuiltInRegistries.ITEM, id, new BlockItem(block, properties));
			IncubatorMod.BLOCKS.put(tier, block);
			IncubatorMod.ITEMS.put(tier, item);
		}
		IncubatorMod.INCUBATOR_BLOCK = IncubatorMod.BLOCKS.get(IncubatorMod.Tier.BASIC);
		IncubatorMod.INCUBATOR_ITEM = IncubatorMod.ITEMS.get(IncubatorMod.Tier.BASIC);
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath(IncubatorMod.MOD_ID, "incubator");
		IncubatorMod.INCUBATOR_BE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id,
				FabricBlockEntityTypeBuilder.create(IncubatorBlockEntity::new, IncubatorMod.BLOCKS.values().toArray(Block[]::new)).build());
		// El cliente necesita saber cuantos huecos tiene la incubadora que abre (depende del nivel y de la config del servidor).
		IncubatorMod.INCUBATOR_MENU = Registry.register(BuiltInRegistries.MENU, id,
				new ExtendedScreenHandlerType<>((containerId, inventory, capacity) -> new IncubatorMenu(containerId, inventory, capacity),
						ByteBufCodecs.VAR_INT.cast()));
		IncubatorMod.OPEN_MENU = (player, incubator) -> player.openMenu(new ExtendedScreenHandlerFactory<Integer>() {
			@Override
			public Integer getScreenOpeningData(ServerPlayer p) {
				return incubator.getContainerSize();
			}

			@Override
			public Component getDisplayName() {
				return incubator.getDisplayName();
			}

			@Override
			public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player p) {
				return incubator.createMenu(containerId, inventory, p);
			}
		});
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries ->
				IncubatorMod.ITEMS.values().forEach(entries::accept));
		ServerLifecycleEvents.SERVER_STARTING.register(server -> IncubatorMod.Config.load(FabricLoader.getInstance().getConfigDir()));
	}
}
