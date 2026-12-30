package org.valkyrienskies.mod.common.entity;

import net.minecraft.entity.Entity;

/**
 * Compile-only copy of VS2's interface. It is NOT put in the jar. It only lets
 * the mod compile without Valkyrien Skies 2. At run time the real VS2
 * interface (same package and name, same method) is used.
 */
public interface ShipMountedToDataProvider {
	ShipMountedToData provideShipMountedToData(Entity passenger, Float partialTicks);
}
