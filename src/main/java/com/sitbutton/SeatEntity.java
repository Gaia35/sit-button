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

	/** Client only: the seat falls on its own in the air (see tickClient). */
	private boolean clientFalling;
	/** Client only: the seat runs the slow shuffle on the ground (see tickClientShuffle). */
	private boolean clientShuffling;
	private int clientShuffleHoldTicks;
	private double clientX;
	private double clientY;
	private double clientZ;
	private double clientVx;
	private double clientVy;
	private double clientVz;

	/**
	 * Client only, VS2 only: yaw (degrees) of the ship's render rotation while
	 * this seat is ship-mounted. VS2 turns the camera by that extra yaw while
	 * the player model is drawn with only the player's own yaw, so the model
	 * render adds this yaw back (see PlayerEntityRendererMixin).
	 */
	private float clientShipRenderYaw;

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

	public void setClientShipRenderYaw(float yaw) {
		this.clientShipRenderYaw = Float.isFinite(yaw) ? yaw : 0.0F;
	}

	public float getClientShipRenderYaw() {
		return this.clientShipRenderYaw;
	}

	/** Slow shuffle input from the seated player. The server and the client seat both get it. */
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
			this.tickClient();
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
	 * Client: fall the seat locally while it is in the air.
	 *
	 * The seat's motion comes from the server. A normal fall is smooth because
	 * the client runs the fall itself every tick. A seated fall used to move
	 * only when a server update arrived, and the faster the fall, the bigger
	 * each step was. So in the air the client runs the same gravity, block move,
	 * and air drag as the server. Server updates still win when they disagree
	 * (landed, in water, on a VS2 ship, pushed sideways).
	 */
	private void tickClient() {
		boolean onShip = VS2Compat.isVs2Loaded() && VS2Compat.isOnShip(this);
		if (this.isOnGround() && !this.isTouchingWater() && !onShip) {
			// On the ground: run the slow shuffle here, every tick (see tickClientShuffle).
			this.clientFalling = false;
			this.tickClientShuffle();
			return;
		}
		this.clientShuffling = false;
		if (this.isOnGround() || this.isTouchingWater() || onShip) {
			// In water or on a VS2 ship: the server or VS2 owns the motion.
			this.clientFalling = false;
			return;
		}

		if (!this.clientFalling) {
			// Start the local fall from the server's position and speed.
			Vec3d velocity = this.getVelocity();
			this.clientX = this.getX();
			this.clientY = this.getY();
			this.clientZ = this.getZ();
			this.clientVx = velocity.x;
			this.clientVy = velocity.y;
			this.clientVz = velocity.z;
			this.clientFalling = true;
			return;
		}

		// The server moved the seat sideways (pushed or corrected): follow the server.
		// The server's vertical position can be older than ours because of network
		// delay, so only the side position is compared.
		if (Math.abs(this.getX() - this.clientX) > 0.75 || Math.abs(this.getZ() - this.clientZ) > 0.75) {
			this.clientFalling = false;
			return;
		}

		double prevX = this.clientX;
		double prevY = this.clientY;
		double prevZ = this.clientZ;

		// Same step as the server's falling code.
		this.setPosition(this.clientX, this.clientY, this.clientZ);
		this.setVelocity(this.clientVx, this.clientVy, this.clientVz);
		this.applyGravity();
		this.move(MovementType.SELF, this.getVelocity());

		if (this.isOnGround()) {
			// Landed: the server owns the position from here.
			this.clientFalling = false;
			return;
		}

		Vec3d moved = this.getVelocity();
		this.clientVx = moved.x * AIR_DRAG_HORIZONTAL;
		this.clientVy = moved.y * AIR_DRAG_VERTICAL;
		this.clientVz = moved.z * AIR_DRAG_HORIZONTAL;
		this.clientX = this.getX();
		this.clientY = this.getY();
		this.clientZ = this.getZ();

		// Draw the seat between last tick's spot and this tick's spot, also when a
		// server update moved it before this tick.
		this.setLastPositionAndAngles(new Vec3d(prevX, prevY, prevZ), this.getYaw(), this.getPitch());

		// Keep the sitting player on the seat this tick: the player's own tick can
		// run before the seat's tick.
		for (Entity passenger : this.getPassengerList()) {
			this.updatePassengerPosition(passenger);
		}
	}

	/**
	 * Client: run the slow shuffle on the ground locally, every tick.
	 *
	 * The seat is moved by the server, so the seat (and the camera with it) used
	 * to move only when a server update arrived. Server updates come in at 20 per
	 * second and do not line up with the client's ticks, so some ticks got no
	 * update and some got two, and the move looked choppy. Now the client runs
	 * the same ground step as the server every tick from the movement keys of the
	 * seated player, so the seat moves the same small step each tick and its
	 * drawn position is even on every frame. Server updates still win when they
	 * disagree (blocked by a wall, a push, or a teleport). When the keys are let
	 * go, the seat waits at the spot it reached until the server has caught up
	 * there, so it does not jump back.
	 */
	private void tickClientShuffle() {
		boolean pressed = this.shuffleX != 0.0F || this.shuffleZ != 0.0F;

		// Latest position from the server: server updates set this between ticks.
		double serverX = this.getX();
		double serverY = this.getY();
		double serverZ = this.getZ();

		if (!pressed) {
			if (!this.clientShuffling) {
				return;
			}
			// The server stops a few ticks after the keys (network delay): hold
			// the spot we reached until it catches up, then let server updates
			// win again. If the server is far away (a push or a teleport),
			// follow it at once.
			double dx = serverX - this.clientX;
			double dz = serverZ - this.clientZ;
			double distanceSq = dx * dx + dz * dz;
			if (distanceSq > 0.25 || distanceSq <= 0.0036
					|| ++this.clientShuffleHoldTicks > 10) {
				this.clientShuffling = false;
				this.clientShuffleHoldTicks = 0;
				return;
			}
			this.setPosition(this.clientX, this.clientY, this.clientZ);
			return;
		}

		this.clientShuffleHoldTicks = 0;
		if (!this.clientShuffling) {
			// Start the local move from the server's position.
			this.clientX = serverX;
			this.clientY = serverY;
			this.clientZ = serverZ;
			this.clientShuffling = true;
		} else if (Math.abs(serverX - this.clientX) > 0.75
				|| Math.abs(serverZ - this.clientZ) > 0.75) {
			// The server moved the seat elsewhere (blocked or corrected): follow it.
			this.clientX = serverX;
			this.clientY = serverY;
			this.clientZ = serverZ;
		}

		double prevX = this.clientX;
		double prevY = this.clientY;
		double prevZ = this.clientZ;

		// Same ground step as the server's tickSeatMovement.
		double stepX = this.shuffleX * SHUFFLE_SPEED;
		double stepZ = this.shuffleZ * SHUFFLE_SPEED;
		this.setPosition(this.clientX, this.clientY, this.clientZ);
		this.setVelocity(stepX, 0.0, stepZ);
		this.applyGravity();
		this.move(MovementType.SELF, this.getVelocity());

		this.clientX = this.getX();
		this.clientY = this.getY();
		this.clientZ = this.getZ();
		this.setVelocity(stepX, 0.0, stepZ);

		// Draw the seat between last tick's spot and this tick's spot.
		this.setLastPositionAndAngles(new Vec3d(prevX, prevY, prevZ), this.getYaw(), this.getPitch());

		// Keep the sitting player on the seat this tick: the player's own tick can
		// run before the seat's tick.
		for (Entity passenger : this.getPassengerList()) {
			this.updatePassengerPosition(passenger);
		}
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
