package dev.lyricraft.test.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pictures for the mod page: no first-person hand (LYRICRAFT_SHOWCASE runs only). */
@Mixin(GameRenderer.class)
public abstract class ShowcaseNoHandMixin {
	@Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true, require = 0)
	private void lyricraftTest$noHand(CallbackInfo ci) {
		if (System.getenv("LYRICRAFT_SHOWCASE") != null) ci.cancel();
	}
}
