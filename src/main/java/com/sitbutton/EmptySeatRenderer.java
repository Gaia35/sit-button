package com.sitbutton;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;

/**
 * Draws nothing. The seat is invisible. Without a registered renderer, the game
 * crashes when it tries to render the seat (the renderer lookup returns null).
 */
public class EmptySeatRenderer extends EntityRenderer<SeatEntity, EntityRenderState> {
	public EmptySeatRenderer(EntityRendererFactory.Context context) {
		super(context);
	}

	@Override
	public EntityRenderState createRenderState() {
		return new EntityRenderState();
	}

	@Override
	public void render(EntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState) {
		// Nothing to draw.
	}
}
