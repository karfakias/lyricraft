package dev.lyricraft.test.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Same with a shader pack on, where Iris draws the hand itself. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.pathways.HandRenderer", remap = false)
public abstract class ShowcaseNoIrisHandMixin {
	@Inject(method = {"renderSolid", "renderTranslucent"}, at = @At("HEAD"), cancellable = true, require = 0)
	private void lyricraftTest$noHand(CallbackInfo ci) {
		if (System.getenv("LYRICRAFT_SHOWCASE") != null) ci.cancel();
	}
}
