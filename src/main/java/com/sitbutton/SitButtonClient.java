package com.sitbutton;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class SitButtonClient implements ClientModInitializer {
	private static final KeyBinding.Category CATEGORY =
			KeyBinding.Category.create(Identifier.of(SitButton.MOD_ID, "main"));

	private static KeyBinding toggleKey;

	@Override
	public void onInitializeClient() {
		// The seat is invisible, but it still needs a renderer. A custom entity
		// type without one crashes the client as soon as the seat is spawned.
		EntityRendererRegistry.register(SitButton.SEAT, EmptySeatRenderer::new);

		SitConfig.load();

		toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.sitbutton.toggle",
				InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_V,
				CATEGORY));

		// Use the key saved in config/sitbutton.json.
		if (!toggleKey.getBoundKeyTranslationKey().equals(SitConfig.getKeyId())) {
			toggleKey.setBoundKey(SitConfig.getKey());
			KeyBinding.updateKeysByCode();
		}

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (toggleKey.wasPressed()) {
				if (client.player != null && client.getNetworkHandler() != null) {
					ClientPlayNetworking.send(new TogglePayload());
				}
			}

			// If the key is changed in the vanilla Controls menu, save it to the config file too.
			String bound = toggleKey.getBoundKeyTranslationKey();
			if (!bound.equals(SitConfig.getKeyId())) {
				SitConfig.setKeyId(bound);
				SitConfig.save();
			}
		});

		// Add a "Sit Button..." button to the vanilla Key Binds screen.
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (screen instanceof KeybindsScreen) {
				ButtonWidget settingsButton = ButtonWidget.builder(
								Text.translatable("screen.sitbutton.config.open"),
								button -> client.setScreen(new SitButtonConfigScreen(screen)))
						.dimensions(scaledWidth - 108, 6, 100, 18)
						.build();
				Screens.getButtons(screen).add(settingsButton);
			}
		});

		// Client-side command: /sitbutton config (also /sitbutton). Works on any server.
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			dispatcher.register(ClientCommandManager.literal("sitbutton")
					.executes(context -> openConfigScreen(context.getSource().getClient()))
					.then(ClientCommandManager.literal("config")
							.executes(context -> openConfigScreen(context.getSource().getClient()))));
		});
	}

	private static int openConfigScreen(MinecraftClient client) {
		client.execute(() -> client.setScreen(new SitButtonConfigScreen(null)));
		return 1;
	}

	public static KeyBinding getKeyBinding() {
		return toggleKey;
	}

	/** Set a new sit key, update the live binding, and save it to the config file. */
	public static void applyKey(InputUtil.Key key) {
		toggleKey.setBoundKey(key);
		KeyBinding.updateKeysByCode();
		SitConfig.setKeyId(key.getTranslationKey());
		SitConfig.save();
	}

	/** Put the sit key back to V. */
	public static void resetKey() {
		applyKey(InputUtil.fromTranslationKey(SitConfig.DEFAULT_KEY));
	}
}
