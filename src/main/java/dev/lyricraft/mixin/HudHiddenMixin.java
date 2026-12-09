package dev.lyricraft.mixin;

import dev.lyricraft.hud.style.CinematicShots;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Minimaps off during a cinematic shot.
 *
 * Xaero's Minimap, JourneyMap, VoxelMap and most other HUD mods hide themselves on F1, and in 26.3
 * the only way for them to know is {@code gui.hud.isHidden()}. So while the Edit style is on an
 * angle we answer "hidden" to anyone who asks. Vanilla's own HUD (and every Fabric HUD layer,
 * our lyrics included) reads the private field, not this method, so chat, titles and the lyrics
 * stay. Toasts are kept too, see {@link ToastKeepMixin}.
 */
@Mixin(Hud.class)
public abstract class HudHiddenMixin {
	@Inject(method = "isHidden", at = @At("HEAD"), cancellable = true, require = 0)
	private void lyricraft$hiddenOnAngle(CallbackInfoReturnable<Boolean> cir) {
		if (!CinematicShots.realHud && CinematicShots.onAngle()) cir.setReturnValue(true);
	}
}
