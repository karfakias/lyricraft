package dev.lyricraft.mixin;

import dev.lyricraft.hud.style.CinematicShots;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Toasts (our tips, the G popup, advancements) still show during a shot: only the real F1 hides them. */
@Mixin(ToastManager.class)
public abstract class ToastKeepMixin {
	@WrapOperation(method = "extractRenderState",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;isHidden()Z"), require = 0)
	private boolean lyricraft$realHidden(Hud hud, Operation<Boolean> original) {
		CinematicShots.realHud = true;
		try {
			return original.call(hud);
		} finally {
			CinematicShots.realHud = false;
		}
	}
}
