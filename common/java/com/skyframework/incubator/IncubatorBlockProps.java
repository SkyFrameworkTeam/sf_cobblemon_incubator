package com.skyframework.incubator;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

final class IncubatorBlockProps {
	private IncubatorBlockProps() {
	}

	static BlockBehaviour.Properties create(IncubatorMod.Tier tier) {
		BlockBehaviour.Properties properties = BlockBehaviour.Properties.of().strength(2.5F).sound(SoundType.METAL).lightLevel(state -> 7);
		return switch (tier) {
			case BASIC, IRON -> properties.mapColor(MapColor.METAL);
			case DIAMOND -> properties.mapColor(MapColor.DIAMOND).strength(4.0F);
			case NETHERITE -> properties.mapColor(MapColor.COLOR_BLACK).strength(6.0F, 1200.0F).sound(SoundType.NETHERITE_BLOCK);
		};
	}
}
