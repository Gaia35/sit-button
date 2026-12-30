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

	/** Below this vertical speed the player counts as falling, not standing. */
	private static final double FALLING_SPEED = -0.05;

	private SitManager() {
	}

	public static void toggle(ServerPlayerEntity player, TogglePayload input) {
		if (player.getRootVehicle() instanceof SeatEntity seat) {
			// Stand up: remove the passenger first, then the seat.
			standUp(player, seat);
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

		// Start the seat where the client pressed the key (kept near the server's
		// copy), so sitting in a jump does not pull the player back to an older spot.
		double x = offset(player.getX(), input.x(), MAX_HORIZONTAL_OFFSET);
		double y = offset(player.getY(), input.y(), MAX_VERTICAL_OFFSET);
		double z = offset(player.getZ(), input.z(), MAX_HORIZONTAL_OFFSET);
		Vec3d velocity = startVelocity(player, input);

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

	/**
	 * Speed the seat starts with. On the ground it is zero (the seat stays put,
	 * the same as 1.0.3). In the air it is the player's speed: a jump or sprint
	 * jump keeps its forward and upward speed, and a fall never starts with zero
	 * vertical speed.
	 */
	private static Vec3d startVelocity(ServerPlayerEntity player, TogglePayload input) {
		Vec3d serverMove = player.getMovement();
		double serverVy = finiteOrZero(serverMove.y);
		double clientVy = finiteOrZero(input.vy());

		boolean falling = clientVy < FALLING_SPEED || serverVy < FALLING_SPEED;
		if (input.onGround() && !falling) {
			// On the ground the seat starts still, so it stays put.
			return Vec3d.ZERO;
		}

		double vx = finiteOrZero(input.vx());
		double vz = finiteOrZero(input.vz());
		if (vx == 0.0 && vz == 0.0) {
			// The client value is zero or missing: use the server's last movement.
			vx = finiteOrZero(serverMove.x);
			vz = finiteOrZero(serverMove.z);
		}

		// Vertical speed: if either side sees a fall, use the faster (more
		// downward) value, so a falling player never loses their fall speed.
		double vy;
		if (clientVy < 0.0) {
			vy = serverVy < 0.0 ? Math.min(clientVy, serverVy) : clientVy;
		} else {
			vy = serverVy < FALLING_SPEED ? serverVy : clientVy;
		}

		double horizontal = Math.sqrt(vx * vx + vz * vz);
		if (horizontal > MAX_HORIZONTAL_SPEED) {
			vx = vx / horizontal * MAX_HORIZONTAL_SPEED;
			vz = vz / horizontal * MAX_HORIZONTAL_SPEED;
		}
		vy = clampValue(vy, -MAX_VERTICAL_SPEED, MAX_VERTICAL_SPEED);
		return new Vec3d(vx, vy, vz);
	}

	/** Server: the player left the game. End sitting and remove the seat. */
	public static void onPlayerLeave(ServerPlayerEntity player) {
		clearSeat(player);
	}

	/**
	 * Server: the player joined the game. Clear any leftover seat riding, for
	 * example from a save made by an older version or after a server crash.
	 */
	public static void onPlayerJoin(ServerPlayerEntity player) {
		clearSeat(player);
		player.fallDistance = 0.0;
	}

	private static void clearSeat(ServerPlayerEntity player) {
		if (player.getRootVehicle() instanceof SeatEntity seat) {
			standUp(player, seat);
		}
	}

	private static void standUp(ServerPlayerEntity player, SeatEntity seat) {
		// Remove the passenger first, then the seat. The seat also discards
		// itself when its last passenger leaves.
		player.stopRiding();
		seat.discard();
	}

	/** Moves base by (value - base), kept within +/- limit of base. */
	private static double offset(double base, double value, double limit) {
		return base + clampValue(value - base, -limit, limit);
	}

	private static double clampValue(double value, double min, double max) {
		if (!Double.isFinite(value)) {
			return 0.0;
		}
		return MathHelper.clamp(value, min, max);
	}

	private static double finiteOrZero(double value) {
		return Double.isFinite(value) ? value : 0.0;
	}
}
