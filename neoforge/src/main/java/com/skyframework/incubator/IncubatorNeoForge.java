package com.skyframework.incubator;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(IncubatorMod.MOD_ID)
public class IncubatorNeoForge {
	public IncubatorNeoForge(IEventBus modBus) {
		IncubatorMod.Config.load(FMLPaths.CONFIGDIR.get());
		ResourceLocation baseId = ResourceLocation.fromNamespaceAndPath(IncubatorMod.MOD_ID, "incubator");
		modBus.addListener((RegisterEvent event) -> {
			event.register(Registries.BLOCK, helper -> {
				for (IncubatorMod.Tier tier : IncubatorMod.Tier.values()) {
					Block block = new IncubatorBlock(IncubatorBlockProps.create(tier), tier);
					helper.register(ResourceLocation.fromNamespaceAndPath(IncubatorMod.MOD_ID, tier.id), block);
					IncubatorMod.BLOCKS.put(tier, block);
				}
				IncubatorMod.INCUBATOR_BLOCK = IncubatorMod.BLOCKS.get(IncubatorMod.Tier.BASIC);
			});
			event.register(Registries.ITEM, helper -> {
				for (IncubatorMod.Tier tier : IncubatorMod.Tier.values()) {
					Item.Properties properties = new Item.Properties();
					if (tier == IncubatorMod.Tier.NETHERITE) {
						properties.fireResistant().rarity(Rarity.EPIC);
					}
					Item item = new BlockItem(IncubatorMod.BLOCKS.get(tier), properties);
					helper.register(ResourceLocation.fromNamespaceAndPath(IncubatorMod.MOD_ID, tier.id), item);
					IncubatorMod.ITEMS.put(tier, item);
				}
				IncubatorMod.INCUBATOR_ITEM = IncubatorMod.ITEMS.get(IncubatorMod.Tier.BASIC);
			});
			event.register(Registries.BLOCK_ENTITY_TYPE, helper -> {
				IncubatorMod.INCUBATOR_BE = BlockEntityType.Builder.of(IncubatorBlockEntity::new,
						IncubatorMod.BLOCKS.values().toArray(Block[]::new)).build(null);
				helper.register(baseId, IncubatorMod.INCUBATOR_BE);
			});
			event.register(Registries.MENU, helper -> {
				// El cliente necesita saber cuantos huecos tiene la incubadora que abre.
				IncubatorMod.INCUBATOR_MENU = IMenuTypeExtension.create((containerId, inventory, buf) ->
						new IncubatorMenu(containerId, inventory, buf.readVarInt()));
				helper.register(baseId, IncubatorMod.INCUBATOR_MENU);
			});
		});
		IncubatorMod.OPEN_MENU = (player, incubator) -> player.openMenu(incubator, buf -> buf.writeVarInt(incubator.getContainerSize()));
		modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
			if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
				IncubatorMod.ITEMS.values().forEach(event::accept);
			}
		});
		NeoForge.EVENT_BUS.addListener((ServerStartingEvent event) -> IncubatorMod.Config.load(FMLPaths.CONFIGDIR.get()));
	}
}
