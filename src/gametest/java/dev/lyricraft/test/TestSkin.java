package dev.lyricraft.test;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * A real skin (and cape) for the test player in screenshot runs, from PNG files given in
 * LYRICRAFT_SKIN / LYRICRAFT_CAPE (LYRICRAFT_SKIN_SLIM=1 for the slim arms). Tests only.
 */
public final class TestSkin {
	private TestSkin() {}

	private static PlayerSkin skin;
	private static boolean tried;

	/** The skin to use for the local player, or null for the normal one. Render thread only. */
	public static PlayerSkin get() {
		if (tried) return skin;
		tried = true;
		String body = System.getenv("LYRICRAFT_SKIN");
		if (body == null || body.isBlank()) return null;
		try {
			ClientAsset.Texture b = load("skin", Path.of(body));
			String capeFile = System.getenv("LYRICRAFT_CAPE");
			ClientAsset.Texture cape = capeFile == null || capeFile.isBlank() ? null : load("cape", Path.of(capeFile));
			PlayerModelType model = "1".equals(System.getenv("LYRICRAFT_SKIN_SLIM")) ? PlayerModelType.SLIM : PlayerModelType.WIDE;
			skin = PlayerSkin.insecure(b, cape, cape, model);
		} catch (Exception e) {
			throw new AssertionError("couldn't load the test skin", e);
		}
		return skin;
	}

	private static ClientAsset.Texture load(String name, Path file) throws Exception {
		NativeImage img;
		try (InputStream in = Files.newInputStream(file)) {
			img = NativeImage.read(in);
		}
		Identifier id = Identifier.fromNamespaceAndPath("lyricraft-gametest", "test_" + name);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "lyricraft test " + name, img));
		return new ClientAsset.ResourceTexture(id, id);
	}
}
