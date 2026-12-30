package com.sitbutton;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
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
 * The seat has a small real collision box (0.6 x 0.4). A zero-width box is
 * skipped by the game's block collision lookup for every block that is not a
 * full cube, so the seat would fall through beds, slabs, stairs, and other
 * partial blocks. With a real box the seat rests on the top of any collision
 * shape under it.
 *
 * The seat falls like a player: gravity, block collision, and air drag. When it
 * lands, the game's normal landing code asks the seat for fall damage, and the
 * seat passes the fall distance on to its passenger. So fall damage (and death)
 * works exactly as if the player had landed standing up.
 *
 * On a Valkyrien Skies 2 ship (optional), the seat asks VS2 to carry it with
 * the ship every tick while it stands on a ship block.
 */
public class SeatEntity extends Entity {
	/** Same falling values as a player. */
	private static final double GRAVITY = 0.08;
	private static final double AIR_DRAG_HORIZONTAL = 0.91;
	private static final double AIR_DRAG_VERTICAL = 0.98;

	/**
	 * Slow shuffle on the ground: 0.05 blocks per tick = 1 block per second.
	 * Walking is about 4.3 blocks per second.
	 */
	private static final double SHUFFLE_SPEED = 0.05;

	/** Movement input from the seated player: world direction, length 0..1. */
	private float shuffleX;
	private float shuffleZ;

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
	public boolean isCollidable(Entity entity) {
		return false;
	}

	/**
	 * A seat is only useful while a player sits in it. It is never written to
	 * the world save, so no seat can be left behind in a save. If the mod is
	 * removed later, a player save that points at a seat just finds no seat and
	 * the player stands.
	 */
	@Override
	public boolean shouldSave() {
		return false;
	}

	/**
	 * The player sits at the seat's feet (the top of the block under the seat),
	 * not at the top of the seat's own box.
	 */
	@Override
	protected Vec3d getPassengerAttachmentPos(Entity passenger, EntityDimensions dimensions, float scale) {
		return Vec3d.ZERO;
	}

	@Override
	public boolean damage(ServerWorld world, DamageSource source, float amount) {
		return false;
	}

	@Override
	public Packet<ClientPlayPacketListener> createSpawnPacket(EntityTrackerEntry trackerEntry) {
		return new EntitySpawnS2CPacket(this, trackerEntry);
	}

	/** Server: slow shuffle input from the seated player. */
	public void setShuffleInput(float x, float z) {
		if (!Float.isFinite(x) || !Float.isFinite(z)) {
			x = 0.0F;
			z = 0.0F;
		}
		double length = Math.sqrt(x * x + z * z);
		if (length > 1.0) {
			x = (float) (x / length);
			z = (float) (z / length);
		}
		this.shuffleX = x;
		this.shuffleZ = z;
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

		if (VS2Compat.isVs2Loaded() && VS2Compat.isAvailable()) {
			// On a Valkyrien Skies 2 ship: ask VS2 to carry this seat with the ship.
			VS2Compat.attachSeatToShip(this);
		}

		this.tickSeatMovement();
	}

	/**
	 * Moves the seat with the player. On the ground: slow shuffle in the input
	 * direction, or stand still. In air: gravity, then move with collision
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

		Vec3d velocity = this.getVelocity();
		if (this.isOnGround()) {
			// On the ground: shuffle at a slow steady speed, or stand still when
			// no movement key is pressed.
			velocity = new Vec3d(this.shuffleX * SHUFFLE_SPEED, velocity.y, this.shuffleZ * SHUFFLE_SPEED);
		}
		this.setVelocity(velocity);

		this.applyGravity();
		this.move(MovementType.SELF, this.getVelocity());

		if (this.isOnGround()) {
			this.setVelocity(this.shuffleX * SHUFFLE_SPEED, 0.0, this.shuffleZ * SHUFFLE_SPEED);
		} else {
			Vec3d moved = this.getVelocity();
			this.setVelocity(
					moved.x * AIR_DRAG_HORIZONTAL,
					moved.y * AIR_DRAG_VERTICAL,
					moved.z * AIR_DRAG_HORIZONTAL);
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

		// No passengers left: the seat is not needed any more. Remove it right
		// away, so leaving the game or sneaking off never leaves an empty seat.
		if (!this.isRemoved() && this.getPassengerList().isEmpty()) {
			this.discard();
		}
	}
}
