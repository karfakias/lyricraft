package dev.lyricraft.test.mixin;

import dev.lyricraft.test.TestSkin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Screenshot runs: the test player wears the skin from LYRICRAFT_SKIN. */
@Mixin(AbstractClientPlayer.class)
public abstract class TestSkinMixin {
	@Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
	private void lyricraftTest$skin(CallbackInfoReturnable<PlayerSkin> cir) {
		if ((Object) this != Minecraft.getInstance().player) return;
		PlayerSkin s = TestSkin.get();
		if (s != null) cir.setReturnValue(s);
	}
}
