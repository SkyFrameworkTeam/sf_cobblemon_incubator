package com.skyframework.incubator.client;

import com.skyframework.incubator.EggHelper;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Solo cliente. Añade "Sexo: ♂ Macho" al tooltip de un huevo de Cobbreeding que ya tiene el sexo decidido (al pasar por
 * una incubadora), esté donde esté (inventario, cofre, mano). Lo enganchan Fabric (ItemTooltipCallback) y NeoForge
 * (ItemTooltipEvent).
 */
public final class EggTooltip {
	private EggTooltip() {
	}

	public static void append(ItemStack stack, List<Component> lines) {
		if (!EggHelper.isEgg(stack)) {
			return;
		}
		List<Component> extra = new ArrayList<>();
		IncubatorScreen.genderLine(stack, extra);
		if (!extra.isEmpty()) {
			// Justo debajo del nombre del objeto.
			lines.addAll(Math.min(1, lines.size()), extra);
		}
	}
}
