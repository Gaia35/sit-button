package com.sitbutton;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Client-to-server packet: the player pressed the sit key.
 *
 * It also carries the player's own position, speed, and ground state at the
 * moment of the press. The server starts the seat there, so a player who sits
 * in mid-air does not get pulled back to the server's older copy of their
 * position, and the jump's speed (upward and forward, sprint included) goes
 * into the seat.
 */
public record TogglePayload(
		double x, double y, double z,
		double vx, double vy, double vz,
		boolean onGround) implements CustomPayload {
	public static final CustomPayload.Id<TogglePayload> ID =
			new CustomPayload.Id<>(Identifier.of(SitButton.MOD_ID, "toggle"));

	public static final PacketCodec<RegistryByteBuf, TogglePayload> CODEC =
			PacketCodec.of(
					(payload, buf) -> {
						buf.writeDouble(payload.x);
						buf.writeDouble(payload.y);
						buf.writeDouble(payload.z);
						buf.writeDouble(payload.vx);
						buf.writeDouble(payload.vy);
						buf.writeDouble(payload.vz);
						buf.writeBoolean(payload.onGround);
					},
					buf -> new TogglePayload(
							buf.readDouble(), buf.readDouble(), buf.readDouble(),
							buf.readDouble(), buf.readDouble(), buf.readDouble(),
							buf.readBoolean()));

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
