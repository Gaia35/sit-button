package com.sitbutton;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.server.network.EntityTrackerEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.world.World;

/**
 * An invisible, immovable seat. A sitting player is a passenger of this entity,
 * so the game uses the normal riding pose (the same as a boat or minecart).
 */
public class SeatEntity extends Entity {
	public SeatEntity(EntityType<?> type, World world) {
		super(type, world);
		this.noClip = true;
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
	public boolean hasNoGravity() {
		return true;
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

		// Discard the seat when nobody sits in it: after the player stands up,
		// sneaks off, dies, or leaves the game.
		if (this.age > 2 && this.getPassengerList().isEmpty()) {
			this.discard();
		}
	}
}
