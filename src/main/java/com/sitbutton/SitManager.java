package com.sitbutton;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

/**
 * Server-side sit logic. Runs on the server thread.
 */
public final class SitManager {
	private SitManager() {
	}

	public static void toggle(ServerPlayerEntity player) {
		if (player.getVehicle() instanceof SeatEntity seat) {
			// Stand up: remove the passenger first, then the seat.
			player.stopRiding();
			seat.discard();
			return;
		}

		// Already riding something else (boat, horse, minecart...): do nothing.
		if (player.hasVehicle()) {
			return;
		}

		if (player.isSpectator() || player.isDead()) {
			return;
		}

		SeatEntity seat = new SeatEntity(SitButton.SEAT, player.getEntityWorld());
		// Put the seat at the block the player stands on, so the sitting player
		// rests on the ground at their feet.
		BlockPos pos = player.getBlockPos();
		seat.setPosition(player.getX(), pos.getY(), player.getZ());
		seat.setYaw(player.getYaw());
		player.getEntityWorld().spawnEntity(seat);
		player.startRiding(seat);
	}
}
