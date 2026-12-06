package dev.lyricraft.hud;

import dev.lyricraft.Config;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.network.chat.Component;

/**
 * Little tips that slide in at the top right, like Minecraft's own tutorial hints. Each one
 * shows once (remembered in the config), never more than one at a time, and only while a
 * song is playing.
 */
public final class Tips {
	private Tips() {}

	private static final boolean TESTING = FabricLoader.getInstance().isModLoaded("lyricraft-gametest");
	private static long lastShown;
	private static long playingSince = -1;

	/** Called every client tick. */
	public static void tick(Minecraft mc, Config cfg, boolean playing, KeyMapping styleKey, KeyMapping menuKey) {
		if (TESTING || mc.player == null || mc.gui.screen() != null || !cfg.enabled) {
			playingSince = -1;
			return;
		}
		long now = System.currentTimeMillis();
		if (!playing) {
			playingSince = -1;
			return;
		}
		if (playingSince < 0) playingSince = now;
		// let the song settle in first, and keep them apart
		if (now - playingSince < 6000 || now - lastShown < 25000) return;

		if (cfg.style != Config.Style.EDIT) {
			show(mc, cfg, "edit_style", TutorialToast.Icons.MOUSE, "New: Edit style",
					"Press " + key(styleKey) + " to turn songs into a Minecraft edit");
		} else {
			show(mc, cfg, "edit_cinematic", TutorialToast.Icons.MOVEMENT_KEYS, "Cinematic shots",
					"Stand still or just fly around, the camera does the rest");
		}
	}

	/** The first time the camera films you on the move. */
	public static void movingShot(Minecraft mc, Config cfg, KeyMapping menuKey) {
		if (TESTING) return;
		show(mc, cfg, "edit_moving", TutorialToast.Icons.MOVEMENT_KEYS, "Filming you on the move",
				"Too much? Calm or Off in " + key(menuKey) + " > Style");
	}

	private static void show(Minecraft mc, Config cfg, String id, TutorialToast.Icons icon, String title, String text) {
		if (cfg.seenTips.contains(id)) return;
		cfg.seenTips.add(id);
		cfg.save();
		lastShown = System.currentTimeMillis();
		mc.gui.toastManager().addToast(new TutorialToast(mc.font, icon, Component.literal(title), Component.literal(text), false, 9000));
	}

	private static String key(KeyMapping k) {
		return k.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT);
	}
}
