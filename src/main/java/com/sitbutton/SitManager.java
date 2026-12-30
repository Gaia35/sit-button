package com.sitbutton;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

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

		// Valkyrien Skies 2 ships: the seat must be carried with the ship.
		if (VS2Compat.isVs2Loaded() && !VS2Compat.isAvailable() && VS2Compat.looksLikeOnShip(player)) {
			// Safe fallback: do not spawn a world-space seat that would fall through the ship.
			player.sendMessage(Text.literal(
					"Sit Button: cannot sit here. This Valkyrien Skies version is not supported for sitting on ships."), false);
			return;
		}

		SeatEntity seat = new SeatEntity(SitButton.SEAT, player.getEntityWorld());
		// The seat starts at the player's feet, so the sitting player rests on
		// the ground (or continues in the air where they are).
		seat.setPosition(player.getX(), player.getY(), player.getZ());
		seat.setYaw(player.getYaw());

		// Hand the current fall over to the seat. On the server, a player's
		// falling speed is their last movement from the client (getMovement).
		// On the ground the seat starts still, so it stays put.
		Vec3d velocity = player.isOnGround() ? Vec3d.ZERO : player.getMovement();
		seat.setVelocity(velocity);
		seat.fallDistance = player.fallDistance;
		player.fallDistance = 0.0;

		player.getEntityWorld().spawnEntity(seat);
		player.startRiding(seat);

		// If the player stood on a VS2 ship, attach the seat right away.
		// The seat also checks this each tick while it is on a ship.
		if (VS2Compat.isVs2Loaded() && VS2Compat.isAvailable()) {
			VS2Compat.attachSeatToShip(seat);
		}
	}
}
