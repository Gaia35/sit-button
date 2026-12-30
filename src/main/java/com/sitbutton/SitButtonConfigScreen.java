package com.sitbutton;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Sit Button settings screen: shows the current key, lets the player set a new
 * key or mouse button, and can reset back to V.
 */
public class SitButtonConfigScreen extends Screen {
	private final Screen parent;
	private boolean listening = false;
	private ButtonWidget keyButton;

	public SitButtonConfigScreen(Screen parent) {
		super(Text.translatable("screen.sitbutton.config.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int centerX = this.width / 2;
		int y = this.height / 2 - 10;

		this.keyButton = ButtonWidget.builder(this.keyButtonText(), button -> {
			this.listening = true;
			this.updateKeyButton();
		}).dimensions(centerX - 110, y, 220, 20).build();
		this.addDrawableChild(this.keyButton);

		this.addDrawableChild(ButtonWidget.builder(
				Text.translatable("screen.sitbutton.config.reset"),
				button -> {
					this.listening = false;
					SitButtonClient.resetKey();
					this.updateKeyButton();
				}).dimensions(centerX - 110, y + 30, 107, 20).build());

		this.addDrawableChild(ButtonWidget.builder(
				Text.translatable("screen.sitbutton.config.done"),
				button -> this.close())
				.dimensions(centerX + 3, y + 30, 107, 20).build());
	}

	private Text keyButtonText() {
		if (this.listening) {
			return Text.translatable("screen.sitbutton.config.listening");
		}

		return Text.translatable("screen.sitbutton.config.key",
				SitButtonClient.getKeyBinding().getBoundKeyLocalizedText());
	}

	private void updateKeyButton() {
		if (this.keyButton != null) {
			this.keyButton.setMessage(this.keyButtonText());
		}
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (this.listening) {
			if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
				// Escape cancels the change instead of closing the screen.
				this.listening = false;
				this.updateKeyButton();
				return true;
			}

			SitButtonClient.applyKey(InputUtil.Type.KEYSYM.createFromCode(input.key()));
			this.listening = false;
			this.updateKeyButton();
			return true;
		}

		return super.keyPressed(input);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (this.listening) {
			SitButtonClient.applyKey(InputUtil.Type.MOUSE.createFromCode(click.button()));
			this.listening = false;
			this.updateKeyButton();
			return true;
		}

		return super.mouseClicked(click, doubled);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);

		int centerX = this.width / 2;
		context.drawCenteredTextWithShadow(this.textRenderer, this.title, centerX, 20, 0xFFFFFFFF);
		context.drawCenteredTextWithShadow(this.textRenderer,
				Text.translatable("screen.sitbutton.config.current",
						SitButtonClient.getKeyBinding().getBoundKeyLocalizedText()),
				centerX, this.height / 2 - 56, 0xFFE0E0E0);
		context.drawCenteredTextWithShadow(this.textRenderer,
				Text.translatable(this.listening
						? "screen.sitbutton.config.listening_hint"
						: "screen.sitbutton.config.hint"),
				centerX, this.height / 2 - 40, 0xFFA0A0A0);
	}

	@Override
	public void close() {
		this.client.setScreen(this.parent);
	}
}
