package com.sitbutton;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.util.InputUtil;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Saves the sit key in config/sitbutton.json, for example:
 * { "key": "key.keyboard.v" }
 */
public final class SitConfig {
	public static final String DEFAULT_KEY = "key.keyboard.v";

	private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("sitbutton.json");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static String keyId = DEFAULT_KEY;

	private SitConfig() {
	}

	/** Reads the config file. Falls back to V when the file is missing or invalid. */
	public static void load() {
		keyId = DEFAULT_KEY;

		try {
			if (!Files.exists(PATH)) {
				return;
			}

			JsonObject root = JsonParser.parseString(Files.readString(PATH, StandardCharsets.UTF_8)).getAsJsonObject();
			if (root.has("key") && root.get("key").isJsonPrimitive()) {
				String saved = root.get("key").getAsString();
				InputUtil.Key key = InputUtil.fromTranslationKey(saved);
				if (key != null && saved.equals(key.getTranslationKey())) {
					keyId = saved;
				}
			}
		} catch (Exception e) {
			keyId = DEFAULT_KEY;
		}
	}

	public static String getKeyId() {
		return keyId;
	}

	public static InputUtil.Key getKey() {
		InputUtil.Key key = InputUtil.fromTranslationKey(keyId);
		return key != null ? key : InputUtil.fromTranslationKey(DEFAULT_KEY);
	}

	public static void setKeyId(String id) {
		if (id == null || id.isEmpty()) {
			return;
		}

		InputUtil.Key key = InputUtil.fromTranslationKey(id);
		if (key != null && id.equals(key.getTranslationKey())) {
			keyId = id;
		}
	}

	public static void save() {
		try {
			JsonObject root = new JsonObject();
			root.addProperty("key", keyId);
			Files.createDirectories(PATH.getParent());
			Files.writeString(PATH, GSON.toJson(root), StandardCharsets.UTF_8);
		} catch (IOException e) {
			// Keep the key in memory even if the file cannot be written.
		}
	}
}
