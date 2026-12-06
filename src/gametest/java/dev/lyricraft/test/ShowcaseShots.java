package dev.lyricraft.test;

import dev.lyricraft.Config;
import dev.lyricraft.LyricraftClient;
import dev.lyricraft.lyrics.Lyrics;
import dev.lyricraft.media.CoverArt;
import dev.lyricraft.media.MediaSnapshot;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Pictures for the mod page: real places (cherry grove, meadow) at golden hour or dusk, far
 * render distance, the player's own skin (LYRICRAFT_SKIN) and a shader pack
 * (LYRICRAFT_SHADERPACK). No hand, hotbar or crosshair: only what Lyricraft draws.
 * LYRICRAFT_SHOWCASE=compare takes two scenes (to pick a shader pack), =full everything.
 * Made-up demo lyrics under real song names. Never waits for "all chunks drawn" (with shaders
 * and a far view that can take forever), only fixed times.
 */
public final class ShowcaseShots implements FabricClientGameTest {
	private static boolean hudHidden;

	@Override
	public void runTest(ClientGameTestContext ctx) {
		String mode = System.getenv("LYRICRAFT_SHOWCASE");
		if (mode == null || mode.isBlank()) return;
		boolean full = mode.equals("full");
		String tag = System.getenv().getOrDefault("LYRICRAFT_SHOT_TAG", "");
		LyricraftClient mod = LyricraftClient.get();
		Config cfg = mod.config;
		Lyrics lyrics = Lyrics.parseLrc(GalleryShots.LRC, GalleryShots.DURATION);
		ctx.getInput().resizeWindow(1920, 1080);
		hideVanillaHud(ctx);
		try (TestSingleplayerContext world = ctx.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(s -> s.setSeed("lyricraft")).create()) {
			TestServerContext server = world.getServer();
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("weather clear");
			server.runOnServer(s -> s.getPlayerList().getPlayers().forEach(p -> p.setGameMode(net.minecraft.world.level.GameType.CREATIVE)));
			ctx.runOnClient(mc -> {
				mc.options.renderDistance().set(16);
				mc.options.guiScale().set(3);
				mc.options.bobView().set(false);
				mc.options.fov().set(70);
				mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
				mc.resizeGui();
				cfg.enabled = true;
				cfg.showNowPlaying = true;
				cfg.cardX = 0f;
				cfg.cardY = 0f;
				cfg.overlay = Config.Overlay.NONE;
				cfg.vibe = Config.Vibe.OFF;
				cfg.online = false;
				cfg.style = Config.Style.EDIT;
				cfg.editEffects = true;
				cfg.editCamera = true;
				cfg.editScenes = true;
				cfg.editCinematic = Config.Cinematic.FULL;
			});
			String pack = System.getenv("LYRICRAFT_SHADERPACK");
			if (pack != null && !pack.isBlank()) {
				ctx.runOnClient(mc -> EditShots.shaderPack(java.nio.file.Path.of(pack)));
				ctx.waitTicks(40);
			}

			if (mode.equals("credits")) {
				go(ctx, world, Biomes.CHERRY_GROVE, 0f);
				server.runCommand("time set 12400");
				credits(ctx, mod, new String[]{"Die With A Smile", "Lady Gaga, Bruno Mars"}, lyrics, tag);
				return;
			}
			if (mode.equals("vista")) {
				vista(ctx, world, mod, cfg, lyrics, tag);
				return;
			}
			if (mode.equals("extra")) {
				extra(ctx, world, mod, cfg, lyrics, tag);
				return;
			}
			int chorus = indexOf(lyrics, "Hold on");
			int night = indexOf(lyrics, "night");
			String[] love = {"Die With A Smile", "Lady Gaga, Bruno Mars"};
			String[] hype = {"Believer", "Imagine Dragons"};
			String[] nc = {"Nightcall", "Kavinsky"};

			// 1) cherry grove at sunset, a love song, the chorus on cinematic angles (hitsync captions)
			go(ctx, world, Biomes.CHERRY_GROVE, 2f);
			server.runCommand("time set 12300");
			start(ctx, mod, love, lyrics);
			play(ctx, mod, love, lyrics, chorus - 1, 50);
			play(ctx, mod, love, lyrics, chorus, 0);
			frames(ctx, tag + "cherry-chorus", full ? 8 : 3, 11);

			// 2) the meadow in the afternoon, a hype song: big block letters out over the view (no HUD at all)
			go(ctx, world, Biomes.MEADOW, -4f);
			server.runCommand("time set 10500");
			ctx.runOnClient(mc -> {
				cfg.editCinematic = Config.Cinematic.OFF;
				cfg.showNowPlaying = false;
			});
			start(ctx, mod, hype, lyrics);
			play(ctx, mod, hype, lyrics, chorus - 2, 60);
			frames(ctx, tag + "meadow-words", full ? 3 : 2, 16);
			ctx.runOnClient(mc -> cfg.showNowPlaying = true);
			if (!full) return;

			// the drop on cinematic angles, same place
			ctx.runOnClient(mc -> cfg.editCinematic = Config.Cinematic.FULL);
			ctx.waitTicks(40);
			play(ctx, mod, hype, lyrics, chorus, 0);
			frames(ctx, tag + "meadow-drop", 8, 10);

			// 3) dusk by the cherry trees, looking east where the stars come out: "night", Nightcall's own look
			go(ctx, world, Biomes.CHERRY_GROVE, 0f);
			server.runCommand("time set 12950");
			ctx.runOnClient(mc -> {
				cfg.editCinematic = Config.Cinematic.OFF;
				cfg.showNowPlaying = false;
			});
			start(ctx, mod, nc, lyrics);
			play(ctx, mod, nc, lyrics, night, 70);
			frames(ctx, tag + "dusk-night", 3, 16);
			ctx.runOnClient(mc -> cfg.showNowPlaying = true);

			// 4) the opening slide of a song with its own look
			play(ctx, mod, nc, lyrics, -1, 26);
			frames(ctx, tag + "slide", 2, 6);

			// 5) other languages, out over the meadow
			go(ctx, world, Biomes.MEADOW, -2f);
			server.runCommand("time set 11200");
			for (String[] l : new String[][]{{"arabic", "نحن نغني تحت ضوء القمر"}, {"korean", "오늘 밤 별빛이 우리를 비춰"}}) {
				Lyrics other = Lyrics.parseLrc("[00:06.00]" + l[1] + "\n[00:10.00]" + l[1] + "\n[00:14.00]", 60_000);
				String[] dyn = {"Dynamite", "BTS"};
				CoverArt.showDemo(track(dyn, 0, 60_000).trackKey(), GalleryShots.cover());
				ctx.runOnClient(mc -> mod.showDemo(null, null));
				ctx.waitTicks(2);
				ctx.runOnClient(mc -> mod.showDemo(track(dyn, 1500, 60_000), other));
				ctx.waitTicks(165);
				ctx.takeScreenshot(tag + "lang-" + l[0]);
			}

			// 6) Echoes in the meadow, late afternoon: a few lines around you
			ctx.runOnClient(mc -> cfg.style = Config.Style.ECHOES);
			String[] plain = {GalleryShots.TITLE, GalleryShots.ARTIST};
			float yaw0 = ctx.computeOnClient(mc -> mc.player.getYRot());
			for (int i = 2; i <= 5; i++) {
				look(ctx, yaw0 - 30f + (i - 2) * 18f, -2f);
				play(ctx, mod, plain, lyrics, i, 60);
			}
			frames(ctx, tag + "echoes", 2, 20);

			// 7) the credits card at sunset
			go(ctx, world, Biomes.CHERRY_GROVE, 0f);
			server.runCommand("time set 12400");
			ctx.runOnClient(mc -> cfg.style = Config.Style.EDIT);
			credits(ctx, mod, love, lyrics, tag);

			ctx.runOnClient(mc -> {
				mod.showDemo(null, null);
				CoverArt.showDemo(null, null);
			});
		}
	}

	/** Close-up scenes at golden hour in the cherry grove: words stamped on the trees, languages, Echoes. */
	private static void extra(ClientGameTestContext ctx, TestSingleplayerContext world, LyricraftClient mod, Config cfg, Lyrics lyrics, String tag) {
		TestServerContext server = world.getServer();
		String[] nc = {"Nightcall", "Kavinsky"};
		go(ctx, world, Biomes.CHERRY_GROVE, 4f, false);
		server.runCommand("time set 12000");
		ctx.runOnClient(mc -> cfg.editCinematic = Config.Cinematic.OFF);
		// the opening slide of a song with its own look
		play(ctx, mod, nc, lyrics, -1, 24);
		frames(ctx, tag + "x-slide", 2, 6);
		// its words on the trees (no card, just the world)
		ctx.waitTicks(80);
		ctx.runOnClient(mc -> cfg.showNowPlaying = false);
		for (int i = 2; i <= 4; i++) {
			play(ctx, mod, nc, lyrics, i, 70);
			ctx.takeScreenshot(tag + "x-trees-" + i);
		}
		// other languages on the trees
		for (String[] l : new String[][]{{"arabic", "نحن نغني تحت ضوء القمر"}, {"korean", "오늘 밤 별빛이 우리를 비춰"}, {"greek", "Η νύχτα λάμπει πάνω στη θάλασσα"}}) {
			Lyrics other = Lyrics.parseLrc("[00:06.00]" + l[1] + "\n[00:10.00]" + l[1] + "\n[00:14.00]", 60_000);
			String[] dyn = {"Dynamite", "BTS"};
			CoverArt.showDemo(track(dyn, 0, 60_000).trackKey(), GalleryShots.cover());
			ctx.runOnClient(mc -> mod.showDemo(null, null));
			ctx.waitTicks(2);
			ctx.runOnClient(mc -> mod.showDemo(track(dyn, 1500, 60_000), other));
			ctx.waitTicks(165);
			ctx.takeScreenshot(tag + "x-lang-" + l[0]);
		}
		// Echoes, a few lines around you against the trees
		ctx.runOnClient(mc -> {
			cfg.style = Config.Style.ECHOES;
			cfg.showNowPlaying = true;
		});
		String[] plain = {GalleryShots.TITLE, GalleryShots.ARTIST};
		float yaw0 = ctx.computeOnClient(mc -> mc.player.getYRot());
		for (int i = 2; i <= 5; i++) {
			look(ctx, yaw0 - 25f + (i - 2) * 16f, 0f);
			play(ctx, mod, plain, lyrics, i, 60);
		}
		frames(ctx, tag + "x-echoes", 2, 20);
		ctx.runOnClient(mc -> {
			mod.showDemo(null, null);
			CoverArt.showDemo(null, null);
		});
	}

	/** The meadow view in the late morning (where the big words look best): languages and a song's own slide. */
	private static void vista(ClientGameTestContext ctx, TestSingleplayerContext world, LyricraftClient mod, Config cfg, Lyrics lyrics, String tag) {
		TestServerContext server = world.getServer();
		go(ctx, world, Biomes.MEADOW, -4f);
		server.runCommand("time set 10500");
		ctx.runOnClient(mc -> cfg.editCinematic = Config.Cinematic.OFF);
		String[][] langs = {{"arabic", "نحن نغني تحت ضوء القمر"}, {"korean", "오늘 밤 별빛이 우리를 비춰"}, {"greek", "Η νύχτα λάμπει πάνω στη θάλασσα"}};
		for (String[] l : langs) {
			Lyrics other = Lyrics.parseLrc("[00:06.00]" + l[1] + "\n[00:10.00]" + l[1] + "\n[00:14.00]", 60_000);
			String[] dyn = {"Dynamite", "BTS"};
			CoverArt.showDemo(track(dyn, 0, 60_000).trackKey(), GalleryShots.cover());
			ctx.runOnClient(mc -> mod.showDemo(null, null));
			ctx.waitTicks(2);
			ctx.runOnClient(mc -> mod.showDemo(track(dyn, 1500, 60_000), other));
			ctx.waitTicks(165);
			ctx.takeScreenshot(tag + "v-lang-" + l[0]);
		}
		String[] nc = {"Nightcall", "Kavinsky"};
		play(ctx, mod, nc, lyrics, -1, 24);
		frames(ctx, tag + "v-slide", 2, 6);
		ctx.runOnClient(mc -> {
			mod.showDemo(null, null);
			CoverArt.showDemo(null, null);
		});
	}

	/** The credits card after the last line (the song plays a while first, so its opening slide is long gone). */
	private static void credits(ClientGameTestContext ctx, LyricraftClient mod, String[] song, Lyrics lyrics, String tag) {
		start(ctx, mod, song, lyrics);
		play(ctx, mod, song, lyrics, lyrics.lines.size() - 1, 0);
		ctx.waitTicks(20);
		CoverArt.showDemo(track(song, 0, GalleryShots.DURATION).trackKey(), GalleryShots.cover());
		ctx.runOnClient(mc -> mod.showDemo(track(song, lyrics.lines.getLast().endMs() + 2500, GalleryShots.DURATION), lyrics));
		frames(ctx, tag + "credits", 2, 25);
	}

	/** Only what Lyricraft draws: no hotbar, hearts, crosshair... for these pictures. */
	private static void hideVanillaHud(ClientGameTestContext ctx) {
		if (hudHidden) return;
		hudHidden = true;
		ctx.runOnClient(mc -> {
			for (Identifier id : new Identifier[]{VanillaHudElements.CROSSHAIR, VanillaHudElements.HOTBAR, VanillaHudElements.HEALTH_BAR,
					VanillaHudElements.ARMOR_BAR, VanillaHudElements.FOOD_BAR, VanillaHudElements.AIR_BAR, VanillaHudElements.INFO_BAR,
					VanillaHudElements.EXPERIENCE_LEVEL, VanillaHudElements.INFO_BAR_FOREGROUND, VanillaHudElements.HELD_ITEM_TOOLTIP,
					VanillaHudElements.MOB_EFFECTS, VanillaHudElements.OVERLAY_MESSAGE}) {
				HudElementRegistry.replaceElement(id, vanilla -> (g, delta) -> { });
			}
		});
	}

	/**
	 * Goes to the nearest spot of that biome, stands on the ground and faces the most open view
	 * (the way the land drops away the most), so the words have a landscape behind them.
	 */
	private static void go(ClientGameTestContext ctx, TestSingleplayerContext world, ResourceKey<Biome> biome, float pitch) {
		go(ctx, world, biome, pitch, true);
	}

	/** open = face the widest view; otherwise face the trees and slopes close by, for words stamped up close. */
	private static void go(ClientGameTestContext ctx, TestSingleplayerContext world, ResourceKey<Biome> biome, float pitch, boolean open) {
		TestServerContext server = world.getServer();
		BlockPos found = server.computeOnServer(s -> {
			var lvl = s.overworld();
			var hit = lvl.findClosestBiome3d(h -> h.is(biome), lvl.getRespawnData().pos(), 6400, 32, 64);
			return hit == null ? null : hit.getFirst();
		});
		if (found == null) throw new AssertionError("no " + biome.identifier() + " near spawn");
		int x = found.getX(), z = found.getZ();
		server.runCommand("tp @a " + x + " 220 " + z);
		ctx.waitTicks(60);
		int[] best = server.computeOnServer(s -> {
			var lvl = s.overworld();
			int y0 = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			int bestYaw = 0, bestScore = Integer.MIN_VALUE;
			for (int yaw = 0; yaw < 360; yaw += 45) {
				double r = Math.toRadians(yaw);
				int score = 0;
				for (int d = 10; d <= 60; d += 10) {
					int hx = x + (int) Math.round(-Math.sin(r) * d), hz = z + (int) Math.round(Math.cos(r) * d);
					int dh = y0 - lvl.getHeight(Heightmap.Types.MOTION_BLOCKING, hx, hz);
					score += open ? dh : (d <= 20 ? -dh : 0);
				}
				if (score > bestScore) {
					bestScore = score;
					bestYaw = yaw;
				}
			}
			return new int[]{y0, bestYaw};
		});
		server.runCommand(String.format("tp @a %d.5 %d %d.5 %d %s", x, best[0], z, best[1], pitch));
		ctx.waitTicks(120);
		look(ctx, best[1], pitch);
	}

	/** Starts the song and lets the opening slide go by, so it isn't in the shots. */
	private static void start(ClientGameTestContext ctx, LyricraftClient mod, String[] song, Lyrics lyrics) {
		play(ctx, mod, song, lyrics, -1, 100);
	}

	/** Plays the song from just before a line (or the start, for -1) and waits. */
	private static void play(ClientGameTestContext ctx, LyricraftClient mod, String[] song, Lyrics lyrics, int line, int ticks) {
		long at = line < 0 ? 3000 : lyrics.lines.get(line).startMs() - 60;
		CoverArt.showDemo(track(song, 0, GalleryShots.DURATION).trackKey(), GalleryShots.cover());
		ctx.runOnClient(mc -> mod.showDemo(track(song, at, GalleryShots.DURATION), lyrics));
		if (ticks > 0) ctx.waitTicks(ticks);
	}

	private static void frames(ClientGameTestContext ctx, String name, int count, int gap) {
		for (int i = 1; i <= count; i++) {
			ctx.waitTicks(gap);
			ctx.takeScreenshot(name + "-" + i);
		}
	}

	private static void look(ClientGameTestContext ctx, float yaw, float pitch) {
		ctx.runOnClient(mc -> {
			mc.player.setYRot(yaw);
			mc.player.setXRot(pitch);
			mc.player.yRotO = yaw;
			mc.player.xRotO = pitch;
		});
		ctx.waitTicks(2);
	}

	private static int indexOf(Lyrics lyrics, String text) {
		for (int i = 0; i < lyrics.lines.size(); i++) if (lyrics.lines.get(i).text().contains(text)) return i;
		throw new AssertionError("no line with " + text);
	}

	private static MediaSnapshot track(String[] song, long posMs, long duration) {
		return new MediaSnapshot("Spotify.exe", song[0], song[1], "Demo", posMs, duration, true, System.nanoTime());
	}
}
