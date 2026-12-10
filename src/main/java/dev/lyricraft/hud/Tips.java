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
	private static final java.util.Set<String> triedThisSession = new java.util.HashSet<>();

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
			show(mc, cfg, "edit_style_2", TutorialToast.Icons.MOUSE, "New: Edit style",
					"Press " + key(styleKey) + " to turn songs into a Minecraft edit");
		}
	}

	/** The first time the camera cuts to a cinematic shot: what it is and how to control it. */
	public static void cinematicShot(Minecraft mc, Config cfg, KeyMapping cinematicKey) {
		if (TESTING) return;
		show(mc, cfg, "edit_cinematic_2", TutorialToast.Icons.MOVEMENT_KEYS, "Cinematic shot",
				"Press " + key(cinematicKey) + ": off, calm or full");
	}

	/** The first time the camera films you on the move. */
	public static void movingShot(Minecraft mc, Config cfg, KeyMapping cinematicKey) {
		if (TESTING) return;
		show(mc, cfg, "edit_moving_2", TutorialToast.Icons.MOVEMENT_KEYS, "Filming you on the move",
				"Too much? " + key(cinematicKey) + " for calm or off");
	}

	private static void show(Minecraft mc, Config cfg, String id, TutorialToast.Icons icon, String title, String text) {
		// never two at once: if one just showed, this one waits for next time
		if (cfg.seenTips.contains(id) || triedThisSession.contains(id)
				|| System.currentTimeMillis() - lastShown < 20000) return;
		triedThisSession.add(id);
		lastShown = System.currentTimeMillis();
		mc.gui.toastManager().addToast(new TipToast(mc, cfg, id, icon, Component.literal(title), Component.literal(text)));
	}

	/** Only counts as seen once it has really been on screen for a couple of seconds. */
	private static final class TipToast extends TutorialToast {
		private final Config cfg;
		private final String id;
		private long firstDrawn = -1;

		TipToast(Minecraft mc, Config cfg, String id, Icons icon, Component title, Component text) {
			super(mc.font, icon, title, text, false, 9000);
			this.cfg = cfg;
			this.id = id;
		}

		@Override
		public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, long time) {
			super.extractRenderState(g, font, time);
			long now = System.currentTimeMillis();
			if (firstDrawn < 0) firstDrawn = now;
			if (now - firstDrawn > 2000 && !cfg.seenTips.contains(id)) {
				cfg.seenTips.add(id);
				cfg.save();
			}
		}
	}

	private static String key(KeyMapping k) {
		return k.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT);
	}
}
