package com.sitbutton;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.server.network.EntityTrackerEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * An invisible seat. A sitting player is a passenger of this entity, so the game
 * uses the normal riding pose (the same as a boat or minecart).
 *
 * The seat falls like a player: gravity, block collision, and air drag. When it
 * lands, the game's normal landing code asks the seat for fall damage, and the
 * seat passes the fall distance on to its passenger. So fall damage (and death)
 * works exactly as if the player had landed standing up.
 */
public class SeatEntity extends Entity {
	/** Same falling values as a player. */
	private static final double GRAVITY = 0.08;
	private static final double AIR_DRAG_HORIZONTAL = 0.91;
	private static final double AIR_DRAG_VERTICAL = 0.98;

	public SeatEntity(EntityType<?> type, World world) {
		super(type, world);
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
	}

	@Override
	protected void readCustomData(ReadView view) {
	}

	@Override
	protected void writeCustomData(WriteView view) {
	}

	@Override
	protected double getGravity() {
		return GRAVITY;
	}

	@Override
	public boolean canHit() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	public boolean damage(ServerWorld world, DamageSource source, float amount) {
		return false;
	}

	@Override
	public Packet<ClientPlayPacketListener> createSpawnPacket(EntityTrackerEntry trackerEntry) {
		return new EntitySpawnS2CPacket(this, trackerEntry);
	}

	@Override
	public void tick() {
		super.tick();

		if (this.getEntityWorld().isClient()) {
			return;
		}

		if (this.getPassengerList().isEmpty()) {
			// Discard the seat when nobody sits in it: after the player stands up,
			// sneaks off, dies, or leaves the game.
			if (this.age > 2) {
				this.discard();
			}
			return;
		}

		this.tickSeatMovement();
	}

	/**
	 * Moves the seat with the player. Air: gravity, then move with collision
	 * (Entity.move tracks fall distance and calls the normal landing code).
	 */
	private void tickSeatMovement() {
		if (this.isTouchingWater()) {
			// Float gently, so the seat does not sink to the bottom of the water.
			Vec3d velocity = this.getVelocity();
			this.setVelocity(
					velocity.x * 0.8,
					Math.min(velocity.y * 0.8 + 0.02, 0.1),
					velocity.z * 0.8);
			this.move(MovementType.SELF, this.getVelocity());
			return;
		}

		this.applyGravity();
		this.move(MovementType.SELF, this.getVelocity());

		if (this.isOnGround()) {
			// On the ground: stay put and do not slide.
			this.setVelocity(Vec3d.ZERO);
		} else {
			Vec3d velocity = this.getVelocity();
			this.setVelocity(
					velocity.x * AIR_DRAG_HORIZONTAL,
					velocity.y * AIR_DRAG_VERTICAL,
					velocity.z * AIR_DRAG_HORIZONTAL);
		}
	}

	/**
	 * Called when the sitting player stands up, sneaks off, dies, or leaves.
	 * If the seat was in the air, the player takes over the fall: the fall
	 * distance and speed go back to the player, so vanilla falling and fall
	 * damage continue as normal.
	 */
	@Override
	protected void removePassenger(Entity passenger) {
		boolean wasAirborne = !this.isOnGround() && !this.isTouchingWater();
		double carriedFallDistance = this.fallDistance;
		Vec3d carriedVelocity = this.getVelocity();
		super.removePassenger(passenger);

		if (!this.getEntityWorld().isClient()
				&& passenger instanceof ServerPlayerEntity player
				&& !player.isDead()) {
			if (carriedFallDistance > player.fallDistance) {
				player.fallDistance = carriedFallDistance;
			}

			if (wasAirborne) {
				player.setVelocity(carriedVelocity);
				player.velocityDirty = true;
			}
		}

		this.fallDistance = 0.0;
	}
}
