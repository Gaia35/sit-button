package com.sitbutton;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SitButton implements ModInitializer {
	public static final String MOD_ID = "sitbutton";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static final RegistryKey<EntityType<?>> SEAT_KEY =
			RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(MOD_ID, "seat"));

	public static final EntityType<SeatEntity> SEAT = Registry.register(
			Registries.ENTITY_TYPE,
			SEAT_KEY,
			EntityType.Builder.<SeatEntity>create((type, world) -> VS2Compat.createSeat(type, world), SpawnGroup.MISC)
					// Small real box: a zero-width box is skipped by block collision
					// for every block that is not a full cube (beds, slabs, stairs...).
					.dimensions(0.6F, 0.4F)
					.maxTrackingRange(10)
					.build(SEAT_KEY));

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.playC2S().register(TogglePayload.ID, TogglePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SeatMovePayload.ID, SeatMovePayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(TogglePayload.ID, (payload, context) -> {
			ServerPlayerEntity player = context.player();
			context.server().execute(() -> SitManager.toggle(player, payload));
		});

		ServerPlayNetworking.registerGlobalReceiver(SeatMovePayload.ID, (payload, context) -> {
			ServerPlayerEntity player = context.player();
			context.server().execute(() -> {
				if (player.getVehicle() instanceof SeatEntity seat) {
					seat.setShuffleInput(payload.x(), payload.z());
				}
			});
		});

		// Leaving the game while seated ends sitting and removes the seat.
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			SitManager.onPlayerLeave(handler.player);
		});

		// Joining the game always starts standing: clear any leftover seat riding.
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			SitManager.onPlayerJoin(handler.player);
		});
	}
}
