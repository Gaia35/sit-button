package com.sitbutton;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Server-side sit logic. Runs on the server thread.
 */
public final class SitManager {
	/** Limits for the position and speed the client sends with a sit press. */
	private static final double MAX_HORIZONTAL_OFFSET = 2.0;
	private static final double MAX_VERTICAL_OFFSET = 16.0;
	private static final double MAX_HORIZONTAL_SPEED = 2.0;
	private static final double MAX_VERTICAL_SPEED = 5.0;

	private SitManager() {
	}

	public static void toggle(ServerPlayerEntity player, TogglePayload input) {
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

		// Start the seat where the client pressed the key, so the sitting player
		// does not jump back to the server's older copy of their position.
		double x = offset(player.getX(), input.x(), MAX_HORIZONTAL_OFFSET);
		double y = offset(player.getY(), input.y(), MAX_VERTICAL_OFFSET);
		double z = offset(player.getZ(), input.z(), MAX_HORIZONTAL_OFFSET);

		// Carry the player's speed into the seat: a jump or sprint jump stays seated
		// in the air with its forward and upward speed, then lands seated.
		// On the ground the seat starts still, so it stays put.
		Vec3d velocity = Vec3d.ZERO;
		if (!input.onGround()) {
			double vx = clamp(input.vx(), MAX_HORIZONTAL_SPEED);
			double vz = clamp(input.vz(), MAX_HORIZONTAL_SPEED);
			double horizontal = Math.sqrt(vx * vx + vz * vz);
			if (horizontal > MAX_HORIZONTAL_SPEED) {
				vx = vx / horizontal * MAX_HORIZONTAL_SPEED;
				vz = vz / horizontal * MAX_HORIZONTAL_SPEED;
			}
			double vy = clampValue(input.vy(), -MAX_VERTICAL_SPEED, MAX_VERTICAL_SPEED);
			velocity = new Vec3d(vx, vy, vz);
		}

		SeatEntity seat = new SeatEntity(SitButton.SEAT, player.getEntityWorld());
		seat.setPosition(x, y, z);
		seat.setYaw(player.getYaw());

		// Hand the current fall over to the seat. The seat then counts the fall
		// from here and passes it on when it lands.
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

	/** Moves base by (value - base), kept within +/- limit of base. */
	private static double offset(double base, double value, double limit) {
		return base + clampValue(value - base, -limit, limit);
	}

	/** Clamps one speed part to +/- limit. */
	private static double clamp(double value, double limit) {
		return clampValue(value, -limit, limit);
	}

	private static double clampValue(double value, double min, double max) {
		if (!Double.isFinite(value)) {
			return 0.0;
		}
		return MathHelper.clamp(value, min, max);
	}
}
