package com.sitbutton;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.world.World;
import org.valkyrienskies.mod.common.entity.ShipMountedToData;
import org.valkyrienskies.mod.common.entity.ShipMountedToDataProvider;

/**
 * Client-side seat used only when Valkyrien Skies 2 is installed.
 *
 * VS2 draws a ship with the ship's render position, which is updated every
 * frame. For the player riding it, VS2 does the same only for passengers of a
 * vehicle that tells VS2 where the passenger sits on the ship
 * (ShipMountedToDataProvider, like VS2's own helm seats). Then VS2 places the
 * camera and the player model from the ship's render position every frame.
 *
 * Without this, the sitting player moved only on server updates while the ship
 * was drawn smoothly, so the seated player looked like a lower frame rate and
 * jumped to the right spot. This class gives VS2 that data, so a sitting player
 * on a ship stays steady and smooth.
 *
 * This class is loaded only when VS2 is installed and only on the client. The
 * two VS2 types it uses are compile-only copies (src/vs2stub); at run time the
 * real VS2 classes are used.
 */
public class Vs2ClientSeat extends SeatEntity implements ShipMountedToDataProvider {
	public Vs2ClientSeat(EntityType<?> type, World world) {
		super(type, world);
	}

	@Override
	public ShipMountedToData provideShipMountedToData(Entity passenger, Float partialTicks) {
		return (ShipMountedToData) VS2Compat.shipMountedToData(this, passenger);
	}
}
