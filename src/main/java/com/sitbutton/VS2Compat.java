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
 * This class finds the ship under an entity with VS2's own "ships near entity feet" query and
 * then calls vs$dragImmediately on the seat. All VS2 calls use reflection, so the mod still
 * builds and runs without VS2, and a changed VS2 version cannot stop the game.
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
	private static Method transformPosition;
	private static Constructor<?> newVector;
	private static Method vecX;
	private static Method vecY;
	private static Method vecZ;
	private static Method dragImmediately;

	private VS2Compat() {
	}

	private static synchronized void init() {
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
			Class<?> matrix = Class.forName("org.joml.Matrix4dc");
			transformPosition = matrix.getMethod("transformPosition", vec3dc, vec3d);

			Class<?> provider = Class.forName("org.valkyrienskies.mod.common.util.IEntityDraggingInformationProvider");
			dragImmediately = provider.getMethod("vs$dragImmediately", shipClass);

			available = true;
		} catch (Throwable error) {
			SitButton.LOGGER.warn("Sit Button: Valkyrien Skies 2 support is off: {}", error.toString());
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
	 * Returns the VS2 ship the entity stands on, or null. Uses VS2's own check: a ship whose
	 * world area is near the entity's feet, and a non-air ship block just below the feet in
	 * ship space (so slabs, stairs, thin trapdoors, and fences all count).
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
			}
		} catch (Throwable error) {
			disable(error);
		}
		return null;
	}

	private static boolean isShipBlockAt(World world, Object worldToShip, double x, double y, double z)
			throws Exception {
		Object global = newVector.newInstance(x, y, z);
		Object local = newVector.newInstance(0.0, 0.0, 0.0);
		transformPosition.invoke(worldToShip, global, local);
		double lx = (Double) vecX.invoke(local);
		double ly = (Double) vecY.invoke(local);
		double lz = (Double) vecZ.invoke(local);
		// VS2 makes the world return the ship's blocks at ship-space positions.
		BlockPos pos = BlockPos.ofFloored(lx, ly, lz);
		BlockState state = world.getBlockState(pos);
		return !state.isAir();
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
