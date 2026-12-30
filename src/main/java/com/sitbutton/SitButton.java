package com.sitbutton;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public class SitButton implements ModInitializer {
	public static final String MOD_ID = "sitbutton";

	public static final RegistryKey<EntityType<?>> SEAT_KEY =
			RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(MOD_ID, "seat"));

	public static final EntityType<SeatEntity> SEAT = Registry.register(
			Registries.ENTITY_TYPE,
			SEAT_KEY,
			EntityType.Builder.<SeatEntity>create(SeatEntity::new, SpawnGroup.MISC)
					.dimensions(0.0F, 0.0F)
					.maxTrackingRange(10)
					.build(SEAT_KEY));

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.playC2S().register(TogglePayload.ID, TogglePayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(TogglePayload.ID, (payload, context) -> {
			context.server().execute(() -> SitManager.toggle(context.player()));
		});
	}
}
