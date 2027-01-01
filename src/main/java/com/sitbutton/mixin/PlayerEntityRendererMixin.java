package com.sitbutton.mixin;

import com.sitbutton.SeatEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fixes seated third-person rotation on Valkyrien Skies 2 ships.
 *
 * When the seated player rides a ship, VS2 turns the camera by the ship's
 * render rotation on top of the player's yaw, and it keeps the player's yaw in
 * ship space. The player model, however, is drawn in world space with only
 * the player's yaw. So the model was at a fixed angle (the ship's yaw) from
 * the camera: it snapped by that angle when you sat down, and turning the
 * camera never changed that angle.
 *
 * VS2 does the same for its own helm seats, but those are shipyard entities
 * whose model is drawn with the ship rotation. Our seat is a normal world
 * entity. This mixin adds the ship render yaw to the player model's body yaw
 * for a seated player on a ship, so the model turns with the camera as it
 * does on land (and as it did in 1.0.3, before VS2 ship-mounted the rider).
 *
 * On land the stored ship yaw is 0, so nothing changes there. The mixin has no
 * VS2 classes, so it is safe when VS2 is not installed.
 */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
	@Inject(
			method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V",
			at = @At("TAIL"))
	private void sitbutton$shipSeatYaw(LivingEntity entity, LivingEntityRenderState state, float tickDelta,
			CallbackInfo ci) {
		if (!(entity.getVehicle() instanceof SeatEntity seat)) {
			return;
		}
		float shipYaw = seat.getClientShipRenderYaw();
		if (shipYaw == 0.0F) {
			return;
		}
		// Body yaw turns the whole model. relativeHeadYaw is relative to the
		// body, so the head turns with the body by the same amount.
		state.bodyYaw = MathHelper.wrapDegrees(state.bodyYaw + shipYaw);
	}
}
