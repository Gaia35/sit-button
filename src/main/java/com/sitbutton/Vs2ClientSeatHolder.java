package com.sitbutton;

import net.minecraft.entity.EntityType;
import net.minecraft.world.World;

/**
 * Loads {@link Vs2ClientSeat} only when Valkyrien Skies 2 is installed on the
 * client. Without VS2, this class is never loaded, so the VS2 types in
 * Vs2ClientSeat are never looked up.
 */
final class Vs2ClientSeatHolder {
	private Vs2ClientSeatHolder() {
	}

	static SeatEntity create(EntityType<?> type, World world) {
		return new Vs2ClientSeat(type, world);
	}
}
