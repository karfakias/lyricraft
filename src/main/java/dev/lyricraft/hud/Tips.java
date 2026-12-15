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

	/** Off in the automated tests (one test turns them back on to check the timing). */
	public static boolean TESTING = FabricLoader.getInstance().isModLoaded("lyricraft-gametest");
	private static long lastShown;
	private static long playingSince = -1;
	private static final java.util.Set<String> triedThisSession = new java.util.HashSet<>();

	private static dev.lyricraft.lyrics.Lyrics chorusFor;
	/** The song the Edit tip last showed for: it comes back on every new song, but only once each. */
	private static String tippedSong;
	private static boolean[] chorus = new boolean[0];

	/**
	 * Called every client tick. The Edit style tip waits for the moment the song would make a
	 * good edit: the chorus kicking in (found the same way the Edit style finds it). It shows on
	 * every song that has one, once per song, as long as you're not in the Edit style already.
	 *
	 * @param lyrics  the playing song's lyrics, or null when nothing is playing
	 * @param songKey which song it is
	 */
	public static void tick(Minecraft mc, Config cfg, dev.lyricraft.lyrics.Lyrics lyrics, String songKey, long posMs,
			KeyMapping editKey, KeyMapping menuKey) {
		if (TESTING || mc.player == null || mc.gui.screen() != null || !cfg.enabled
				|| lyrics == null || lyrics.lines.isEmpty() || cfg.style == Config.Style.EDIT) {
			playingSince = -1;
			return;
		}
		long now = System.currentTimeMillis();
		if (playingSince < 0) playingSince = now;
		if (songKey == null || songKey.equals(tippedSong) || now - playingSince < 6000 || now - lastShown < 20000) return;
		if (lyrics != chorusFor) {
			chorusFor = lyrics;
			chorus = dev.lyricraft.hud.style.EditStyle.findChorus(lyrics);
		}
		int i = lyrics.activeIndex(posMs);
		// right as a chorus line starts (the first second of it), not halfway through
		if (i < 0 || i >= chorus.length || !chorus[i] || posMs - lyrics.lines.get(i).startMs() > 1000) return;
		String how = editKey.isUnbound()
				? "Pick Edit style in the menu" + (menuKey.isUnbound() ? "" : " (" + key(menuKey) + ")")
				: "Press " + key(editKey) + ": film this chorus as an edit";
		tippedSong = songKey;
		dev.lyricraft.online.Stats.tipShown();
		lastShown = now;
		mc.gui.toastManager().addToast(new TipToast(mc, cfg, null, TutorialToast.Icons.MOUSE,
				Component.literal("Edit moment!"), Component.literal(how)));
	}

	/** The first time the camera cuts to a cinematic shot: what it is and how to control it. */
	public static void cinematicShot(Minecraft mc, Config cfg, KeyMapping menuKey) {
		if (TESTING) return;
		show(mc, cfg, "edit_cinematic_3", TutorialToast.Icons.MOVEMENT_KEYS, "Cinematic shot",
				"Too much? Turn them off in the menu" + menu(menuKey));
	}

	/** The first time the camera films you on the move. */
	public static void movingShot(Minecraft mc, Config cfg, KeyMapping menuKey) {
		if (TESTING) return;
		show(mc, cfg, "edit_moving_3", TutorialToast.Icons.MOVEMENT_KEYS, "Filming you on the move",
				"Too much? Turn it off in the menu" + menu(menuKey));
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
			if (id != null && now - firstDrawn > 2000 && !cfg.seenTips.contains(id)) {
				cfg.seenTips.add(id);
				cfg.save();
			}
		}
	}

	private static String menu(KeyMapping menuKey) {
		return menuKey.isUnbound() ? "" : " (" + key(menuKey) + ")";
	}

	private static String key(KeyMapping k) {
		return k.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT);
	}
}
