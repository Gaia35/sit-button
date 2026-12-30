package com.sitbutton;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Client-to-server packet: slow shuffle input while seated.
 * x and z are the wanted movement direction in the world (length 0..1).
 */
public record SeatMovePayload(float x, float z) implements CustomPayload {
	public static final CustomPayload.Id<SeatMovePayload> ID =
			new CustomPayload.Id<>(Identifier.of(SitButton.MOD_ID, "seat_move"));

	public static final PacketCodec<RegistryByteBuf, SeatMovePayload> CODEC =
			PacketCodec.of(
					(payload, buf) -> {
						buf.writeFloat(payload.x);
						buf.writeFloat(payload.z);
					},
					buf -> new SeatMovePayload(buf.readFloat(), buf.readFloat()));

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
