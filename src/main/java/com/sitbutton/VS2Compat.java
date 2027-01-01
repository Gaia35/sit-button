package com.sitbutton;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/**
 * Optional compatibility with Valkyrien Skies 2 (checked against 2.4.205 on Minecraft 1.21.11).
 *
 * VS2 stores a ship's blocks in ship space, so the server world has no blocks at the ship's
 * world position. Normal entities on a ship work because VS2 carries them: its mixin makes
 * every vanilla Entity implement IEntityDraggingInformationProvider, and its EntityDragger moves
 * any entity with a "last ship stood on" by the ship's movement every tick. The interface has a
 * helper for this: vs$dragImmediately(Ship).
 *
 * VS2 does not drag every entity, though. VSEntityManager checks the entity's class name and id:
 * if the class name contains "SeatEntity", or the id contains the word "seat" or "chair", VS2
 * treats the entity as a "shipyard entity" (DefaultShipyardEntityHandler), and EntityDragger
 * skips shipyard entities. Our entity was called SeatEntity with the id sitbutton:seat, so VS2
 * never dragged it. To fix this, this class pairs the seat entity type with VS2's normal world
 * entity handler (WorldEntityHandler) at startup. The mod also ships the data file
 * data/sitbutton/vs_entities/seat.json, which is VS2's own data pack way to set the same thing.
 *
 * All VS2 calls use reflection, so the mod still builds and runs without VS2, and a changed
 * VS2 version cannot stop the game.
 */
public final class VS2Compat {
	private static final boolean VS2_LOADED = FabricLoader.getInstance().isModLoaded("valkyrienskies");

	private static boolean checked;
	private static boolean available;

	private static Object collisionUtils;
	private static Method shipsNearEntityFeet;
	private static Class<?> shipClass;
	private static Method getTransform;
	private static Method getWorldToShip;
	private static Method getShipToWorldRotation;
	private static Method quatTransform;
	private static Method transformPosition;
	private static Constructor<?> newVector;
	private static Method vecX;
	private static Method vecY;
	private static Method vecZ;
	private static Method dragImmediately;
	private static Method getShipAABB;
	private static Method aabbMinX;
	private static Method aabbMinY;
	private static Method aabbMinZ;
	private static Method aabbMaxX;
	private static Method aabbMaxY;
	private static Method aabbMaxZ;
	private static Constructor<?> shipMountedDataCtor;
	private static boolean shipMountedDataFailed;

	private VS2Compat() {
	}

	public static synchronized void init() {
		if (checked) {
			return;
		}
		checked = true;
		if (!VS2_LOADED) {
			return;
		}
		try {
			Class<?> utils = Class.forName("org.valkyrienskies.mod.common.util.EntityShipCollisionUtils");
			shipsNearEntityFeet = findMethod(utils, "shipsNearEntityFeet", 1, Entity.class);
			if (shipsNearEntityFeet == null) {
				throw new NoSuchMethodException("shipsNearEntityFeet(Entity)");
			}
			if (!Modifier.isStatic(shipsNearEntityFeet.getModifiers())) {
				Field instance = utils.getField("INSTANCE");
				collisionUtils = instance.get(null);
			}

			Class<?> vec3d = Class.forName("org.joml.Vector3d");
			Class<?> vec3dc = Class.forName("org.joml.Vector3dc");
			newVector = vec3d.getConstructor(double.class, double.class, double.class);
			vecX = vec3dc.getMethod("x");
			vecY = vec3dc.getMethod("y");
			vecZ = vec3dc.getMethod("z");

			shipClass = Class.forName("org.valkyrienskies.core.api.ships.Ship");
			getTransform = shipClass.getMethod("getTransform");
			Class<?> transform = Class.forName("org.valkyrienskies.core.api.ships.properties.ShipTransform");
			getWorldToShip = transform.getMethod("getWorldToShip");
			getShipToWorldRotation = transform.getMethod("getShipToWorldRotation");
			Class<?> matrix = Class.forName("org.joml.Matrix4dc");
			transformPosition = matrix.getMethod("transformPosition", vec3dc, vec3d);
			Class<?> quaternion = Class.forName("org.joml.Quaterniondc");
			quatTransform = quaternion.getMethod("transform", vec3dc, vec3d);

			// Ship hull box in ship space, for the "seat a little above the deck" check.
			getShipAABB = shipClass.getMethod("getShipAABB");
			Class<?> aabb = Class.forName("org.joml.primitives.AABBic");
			aabbMinX = aabb.getMethod("minX");
			aabbMinY = aabb.getMethod("minY");
			aabbMinZ = aabb.getMethod("minZ");
			aabbMaxX = aabb.getMethod("maxX");
			aabbMaxY = aabb.getMethod("maxY");
			aabbMaxZ = aabb.getMethod("maxZ");

			Class<?> provider = Class.forName("org.valkyrienskies.mod.common.util.IEntityDraggingInformationProvider");
			dragImmediately = provider.getMethod("vs$dragImmediately", shipClass);

			available = true;
		} catch (Throwable error) {
			SitButton.LOGGER.warn("Sit Button: Valkyrien Skies 2 support is off: {}", error.toString());
		}
		if (available) {
			pairSeatAsWorldEntity();
		}
	}

	/**
	 * VS2 gives an entity "shipyard" handling when its class name has "SeatEntity" or its id has
	 * the word "seat" or "chair", and VSEntityManager.isShipyardEntity stops EntityDragger from
	 * dragging it. Pair our entity type with WorldEntityHandler (the handler players and mobs
	 * use) so VS2 drags the seat with the ship. The data file data/sitbutton/vs_entities/seat.json
	 * does the same thing through VS2's own data pack loader; this call covers both sides at once.
	 */
	private static void pairSeatAsWorldEntity() {
		try {
			Class<?> manager = Class.forName("org.valkyrienskies.mod.common.entity.handling.VSEntityManager");
			Object managerInstance = manager.getField("INSTANCE").get(null);
			Class<?> handlerType = Class.forName("org.valkyrienskies.mod.common.entity.handling.VSEntityHandler");
			Class<?> worldHandlerClass = Class.forName("org.valkyrienskies.mod.common.entity.handling.WorldEntityHandler");
			Object worldHandler = worldHandlerClass.getField("INSTANCE").get(null);
			Method pair = manager.getMethod("pair", EntityType.class, handlerType);
			pair.invoke(managerInstance, SitButton.SEAT, worldHandler);
		} catch (Throwable error) {
			SitButton.LOGGER.warn(
					"Sit Button: could not pair the seat with VS2 world entity handling: {}", error.toString());
		}
	}

	/** Finds a method by name, parameter count, and the type of its first parameter. */
	private static Method findMethod(Class<?> owner, String name, int parameterCount, Class<?> firstParameter) {
		for (Method method : owner.getMethods()) {
			Class<?>[] types = method.getParameterTypes();
			if (method.getName().equals(name) && types.length == parameterCount
					&& types[0].isAssignableFrom(firstParameter)) {
				return method;
			}
		}
		return null;
	}

	public static boolean isVs2Loaded() {
		init();
		return VS2_LOADED;
	}

	public static boolean isAvailable() {
		init();
		return available;
	}

	/**
	 * Returns the VS2 ship the entity stands on, or null.
	 *
	 * VS2's own "ships near entity feet" query gives the ships near the feet. For each one the
	 * feet point is changed into ship space:
	 *  1. a non-air ship block just below the feet (catches slabs, stairs, thin trapdoors), or
	 *     the lower probe VS2 uses for fences and edges, means the entity stands on the ship;
	 *  2. if both are air, the entity is accepted when the feet point is inside the ship's hull
	 *     box in ship space. This keeps the carry when the seat is a little above the deck (a
	 *     small settle after sitting, or just after a jump), so the ship does not sail out from
	 *     under the seat.
	 */
	public static Object findShipStandingOn(Entity entity) {
		init();
		if (!available) {
			return null;
		}
		try {
			@SuppressWarnings("unchecked")
			List<Object> ships = (List<Object>) shipsNearEntityFeet.invoke(collisionUtils, entity);
			if (ships == null || ships.isEmpty()) {
				return null;
			}
			World world = entity.getEntityWorld();
			double x = entity.getX();
			double z = entity.getZ();
			double feetY = entity.getBoundingBox().minY;
			for (Object ship : ships) {
				if (ship == null) {
					continue;
				}
				Object worldToShip = getWorldToShip.invoke(getTransform.invoke(ship));
				// The block right under the feet catches low blocks such as bottom trapdoors.
				if (isShipBlockAt(world, worldToShip, x, feetY - 0.05, z)) {
					return ship;
				}
				// Same lower probe VS2 uses for fences and edges.
				if (isShipBlockAt(world, worldToShip, x, feetY - 0.5, z)) {
					return ship;
				}
				// Seat a little above the deck: inside the hull box in ship space.
				if (isInsideHull(ship, worldToShip, x, feetY, z)) {
					return ship;
				}
			}
		} catch (Throwable error) {
			disable(error);
		}
		return null;
	}

	private static Vec3d toShipSpace(Object worldToShip, double x, double y, double z) throws Exception {
		Object global = newVector.newInstance(x, y, z);
		Object local = newVector.newInstance(0.0, 0.0, 0.0);
		transformPosition.invoke(worldToShip, global, local);
		return new Vec3d((Double) vecX.invoke(local), (Double) vecY.invoke(local), (Double) vecZ.invoke(local));
	}

	private static boolean isShipBlockAt(World world, Object worldToShip, double x, double y, double z)
			throws Exception {
		Vec3d local = toShipSpace(worldToShip, x, y, z);
		// VS2 makes the world return the ship's blocks at ship-space positions.
		BlockPos pos = BlockPos.ofFloored(local.x, local.y, local.z);
		BlockState state = world.getBlockState(pos);
		return !state.isAir();
	}

	/** True if the feet point, in ship space, is inside the ship's hull box. */
	private static boolean isInsideHull(Object ship, Object worldToShip, double x, double feetY, double z)
			throws Exception {
		Object aabb = getShipAABB.invoke(ship);
		if (aabb == null) {
			return false;
		}
		double minX = ((Number) aabbMinX.invoke(aabb)).doubleValue();
		double minY = ((Number) aabbMinY.invoke(aabb)).doubleValue();
		double minZ = ((Number) aabbMinZ.invoke(aabb)).doubleValue();
		double maxX = ((Number) aabbMaxX.invoke(aabb)).doubleValue();
		double maxY = ((Number) aabbMaxY.invoke(aabb)).doubleValue();
		double maxZ = ((Number) aabbMaxZ.invoke(aabb)).doubleValue();
		Vec3d local = toShipSpace(worldToShip, x, feetY, z);
		// AABBic uses block indices, so the hull spans [min, max + 1] on X and Z.
		// X and Z are tight (no extra reach) so sitting next to a ship does not attach.
		// Y is a small band: feet on the deck are at maxY + 1, and a small settle stays in it.
		return local.x >= minX - 0.05 && local.x <= maxX + 1.05
				&& local.z >= minZ - 0.05 && local.z <= maxZ + 1.05
				&& local.y >= minY - 0.5 && local.y <= maxY + 2.0;
	}

	/**
	 * Server: if the seat stands on a VS2 ship, tell VS2 to carry it with the ship.
	 * Returns true when the seat is not on a ship or was attached; false if attaching failed.
	 */
	public static boolean attachSeatToShip(SeatEntity seat) {
		init();
		if (!available) {
			return false;
		}
		Object ship = findShipStandingOn(seat);
		if (ship == null) {
			return true;
		}
		try {
			dragImmediately.invoke(seat, ship);
			return available;
		} catch (Throwable error) {
			disable(error);
			return false;
		}
	}

	/** True if the entity is standing on a VS2 ship. */
	public static boolean isOnShip(Entity entity) {
		return findShipStandingOn(entity) != null;
	}

	/**
	 * Entity factory for the seat type. On a client with VS2 installed, the seat
	 * gets VS2's ship-mount interface (Vs2ClientSeat), so VS2 places the seated
	 * player's camera and body from the ship's render position every frame, the
	 * same way VS2 moves its own helm seats. On the server, and without VS2, the
	 * seat is the plain SeatEntity.
	 */
	public static SeatEntity createSeat(EntityType<?> type, World world) {
		if (world.isClient() && isVs2Loaded()) {
			return Vs2ClientSeatHolder.create(type, world);
		}
		return new SeatEntity(type, world);
	}

	/**
	 * Client, VS2 only: returns a VS2 ShipMountedToData for the ship the seat is
	 * on (ship + where the passenger sits in ship space), or null when the seat is
	 * not on a ship. VS2's per-frame ship-mount path (camera and player model)
	 * reads this from the seat every frame. Built by reflection, so no VS2
	 * dependency.
	 *
	 * The mount point must be the spot where vanilla riding puts the passenger:
	 * the seat's riding position (seat feet, because the seat's passenger
	 * attachment is zero) MINUS the passenger's own vehicle attachment point
	 * (for a player: 0.6 blocks up). Vanilla's updatePassengerPosition subtracts
	 * that point, so on land the seated player sits 0.6 blocks below the seat
	 * origin. VS2's ship path places the passenger exactly at mountPosInShip and
	 * does not subtract it, so without this the sitting player was 0.6 blocks too
	 * high on a ship (and the camera with them).
	 */
	public static Object shipMountedToData(SeatEntity seat, Entity passenger) {
		init();
		if (!available || shipMountedDataFailed) {
			seat.setClientShipRenderYaw(0.0F);
			return null;
		}
		try {
			Object ship = findShipStandingOn(seat);
			if (ship == null) {
				seat.setClientShipRenderYaw(0.0F);
				return null;
			}
			if (seat.getEntityWorld().isClient()) {
				seat.setClientShipRenderYaw(shipRenderYaw(ship));
			}
			if (shipMountedDataCtor == null) {
				Class<?> dataClass =
						Class.forName("org.valkyrienskies.mod.common.entity.ShipMountedToData");
				for (Constructor<?> candidate : dataClass.getConstructors()) {
					Class<?>[] types = candidate.getParameterTypes();
					if (types.length == 2 && types[0].isInstance(ship)) {
						shipMountedDataCtor = candidate;
						break;
					}
				}
				if (shipMountedDataCtor == null) {
					shipMountedDataFailed = true;
					SitButton.LOGGER.warn(
							"Sit Button: VS2 ShipMountedToData not found; smooth ship camera is off.");
					return null;
				}
			}
			Object worldToShip = getWorldToShip.invoke(getTransform.invoke(ship));
			// Same point vanilla riding uses: seat riding position minus the
			// passenger's vehicle attachment point (0.6 up for a player).
			Vec3d mountWorld = seat.getPassengerRidingPos(passenger);
			if (passenger != null) {
				Vec3d attachment = passenger.getVehicleAttachmentPos(seat);
				mountWorld = mountWorld.subtract(attachment);
			}
			Vec3d local = toShipSpace(worldToShip, mountWorld.x, mountWorld.y, mountWorld.z);
			Object mountPos = newVector.newInstance(local.x, local.y, local.z);
			return shipMountedDataCtor.newInstance(ship, mountPos);
		} catch (Throwable error) {
			shipMountedDataFailed = true;
			SitButton.LOGGER.warn("Sit Button: smooth ship camera is off: {}", error.toString());
			return null;
		}
	}

	/**
	 * Yaw (degrees) of the ship's render rotation: the extra turn VS2 adds to a
	 * ship-mounted camera. The player yaw is kept in ship space while mounted,
	 * but the player model is drawn in world space, so the model render needs
	 * this yaw added to face the same way as the camera.
	 */
	private static float shipRenderYaw(Object ship) {
		try {
			Object renderTransform = ship.getClass().getMethod("getRenderTransform").invoke(ship);
			Object rotation = getShipToWorldRotation.invoke(renderTransform);
			Object forward = newVector.newInstance(0.0, 0.0, 1.0);
			Object worldForward = newVector.newInstance(0.0, 0.0, 0.0);
			quatTransform.invoke(rotation, forward, worldForward);
			double x = ((Number) vecX.invoke(worldForward)).doubleValue();
			double z = ((Number) vecZ.invoke(worldForward)).doubleValue();
			if (!Double.isFinite(x) || !Double.isFinite(z) || (x == 0.0 && z == 0.0)) {
				return 0.0F;
			}
			return (float) Math.toDegrees(Math.atan2(-x, z));
		} catch (Throwable error) {
			return 0.0F;
		}
	}

	/**
	 * Fallback only, used when VS2 is loaded but its ship functions are missing: true if the
	 * player is on the ground but the world has no block under the feet, which means a ship.
	 */
	public static boolean looksLikeOnShip(Entity entity) {
		if (!entity.isOnGround()) {
			return false;
		}
		World world = entity.getEntityWorld();
		double feetY = entity.getBoundingBox().minY;
		RaycastContext context = new RaycastContext(
				new Vec3d(entity.getX(), feetY + 0.1, entity.getZ()),
				new Vec3d(entity.getX(), feetY - 2.0, entity.getZ()),
				RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE,
				ShapeContext.absent());
		return world.raycast(context).getType() == HitResult.Type.MISS;
	}

	private static void disable(Throwable error) {
		available = false;
		SitButton.LOGGER.warn("Sit Button: Valkyrien Skies 2 support stopped: {}", error.toString());
	}
}
