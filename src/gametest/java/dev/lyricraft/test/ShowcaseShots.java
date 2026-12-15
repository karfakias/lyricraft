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

			if (mode.equals("pause")) {
				// pausing in the Edit style: everything has to go, nothing left floating (shader packs showed panels)
				go(ctx, world, Biomes.MEADOW, -2f);
				server.runCommand("time set 11000");
				ctx.runOnClient(mc -> {
					cfg.style = Config.Style.EDIT;
					cfg.editCinematic = Config.Cinematic.OFF;
					// low frame rate, like shaders on a normal PC: that's when the faded words got stuck
					mc.options.framerateLimit().set(20);
				});
				String[] song = {"Believer", "Imagine Dragons"};
				start(ctx, mod, song, lyrics);
				play(ctx, mod, song, lyrics, indexOf(lyrics, "Hold on"), 70);
				ctx.takeScreenshot(tag + "pause-0-playing");
				long at = lyrics.lines.get(indexOf(lyrics, "Hold on")).startMs() + 3500;
				ctx.runOnClient(mc -> mod.showDemo(new MediaSnapshot("Spotify.exe", song[0], song[1], "Demo", at,
						GalleryShots.DURATION, false, System.nanoTime()), lyrics));
				for (int t : new int[]{10, 30, 40, 80}) {
					ctx.waitTicks(t);
					ctx.takeScreenshot(tag + "pause-after-" + t);
				}
				return;
			}
			if (mode.equals("minimap")) {
				// minimap mods (Xaero's, JourneyMap, VoxelMap, added with fabric.addMods) go away on a cinematic shot
				go(ctx, world, Biomes.MEADOW, 0f);
				server.runCommand("time set 6000");
				ctx.runOnClient(mc -> {
					cfg.editCinematic = Config.Cinematic.OFF;
					cfg.showNowPlaying = false;
					mc.player.getAbilities().flying = true;
				});
				String[] song = {"Believer", "Imagine Dragons"};
				start(ctx, mod, song, lyrics);
				play(ctx, mod, song, lyrics, 2, 40);
				ctx.takeScreenshot(tag + "minimap-0-cinematic-off");
				ctx.runOnClient(mc -> cfg.editCinematic = Config.Cinematic.FULL);
				double[] p0 = ctx.computeOnClient(mc -> new double[]{mc.player.getX(), mc.player.getY() + 12, mc.player.getZ()});
				for (int t = 0; t < 300; t++) {
					int tt0 = t;
					ctx.runOnClient(mc -> {
						var pl = mc.player;
						// really fly (a teleport every tick reads as standing still), 9 blocks a second north
						if (tt0 == 0) pl.setPos(p0[0], p0[1], p0[2]);
						pl.setDeltaMovement(0, 0, -0.45);
						pl.setYRot(180f);
						pl.yRotO = 180f;
						pl.setXRot(8f);
						pl.xRotO = 8f;
					});
					// a toast mid-shot: toasts (our tips, the G popup) must stay while the minimaps go
					if (t == 100) ctx.runOnClient(mc -> net.minecraft.client.gui.components.toasts.SystemToast.add(mc.gui.toastManager(),
							net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
							net.minecraft.network.chat.Component.literal("Toast during a shot"), net.minecraft.network.chat.Component.literal("still visible")));
					ctx.waitTicks(1);
					if (t % 20 == 10) {
						boolean[] s = ctx.computeOnClient(mc -> new boolean[]{dev.lyricraft.hud.style.CinematicShots.onAngle(), mc.gui.hud.isHidden()});
						int tt = t;
						ctx.runOnClient(mc -> System.out.println("[minimap-test] t=" + tt + " angle=" + s[0] + " hidden=" + s[1]
								+ " screen=" + (mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getName())
								+ " pos=" + mod.tracker.positionMs() + " playing=" + mod.tracker.isPlaying() + " lyrics=" + (mod.lyrics() != null)));
						ctx.takeScreenshot(tag + "minimap-" + String.format("%02d", t / 20 + 1) + (s[0] ? "-angle" : "-normal") + (s[1] ? "-hidden" : "-shown"));
					}
				}
				return;
			}
			if (mode.equals("tip")) {
				// the Edit style tip waits for the chorus
				go(ctx, world, Biomes.MEADOW, 0f);
				server.runCommand("time set 6000");
				ctx.runOnClient(mc -> {
					cfg.style = Config.Style.ECHOES;
					cfg.showNowPlaying = false;
					cfg.seenTips.clear();
					dev.lyricraft.hud.Tips.TESTING = false;
				});
				boolean[] ch = dev.lyricraft.hud.style.EditStyle.findChorus(lyrics);
				int first = -1;
				for (int i = 0; i < ch.length; i++) if (ch[i]) { first = i; break; }
				long chorusAt = lyrics.lines.get(first).startMs();
				System.out.println("[tip-test] first chorus line " + first + " at " + chorusAt + ": " + lyrics.lines.get(first).text());
				// once per song: Believer gets it, Believer again doesn't, a new song gets it again
				String[][] songs = {{"Believer", "Imagine Dragons"}, {"Believer", "Imagine Dragons"}, {"Thunder", "Imagine Dragons"}};
				for (int n = 0; n < songs.length; n++) {
					String[] song = songs[n];
					CoverArt.showDemo(track(song, 0, GalleryShots.DURATION).trackKey(), GalleryShots.cover());
					ctx.runOnClient(mc -> mod.showDemo(track(song, Math.max(0, chorusAt - 9000), GalleryShots.DURATION), lyrics));
					boolean shot = false;
					for (int t = 0; t < 400 && !shot; t++) {
						ctx.waitTicks(1);
						if (ctx.computeOnClient(mc -> mc.gui.toastManager().getToast(net.minecraft.client.gui.components.toasts.TutorialToast.class,
								net.minecraft.client.gui.components.toasts.Toast.NO_TOKEN) != null)) {
							long pos = ctx.computeOnClient(mc -> mod.tracker.positionMs());
							System.out.println("[tip-test] song " + n + " " + song[0] + ": tip up at pos=" + pos + " (chorus at " + chorusAt + ")");
							ctx.waitTicks(15);
							ctx.takeScreenshot(tag + "tip-song" + n);
							shot = true;
						}
					}
					if (!shot) System.out.println("[tip-test] song " + n + " " + song[0] + ": no tip");
					// let the toast go away before the next song
					ctx.waitTicks(220);
				}
				ctx.runOnClient(mc -> {
					System.out.println("[tip-test] seenTips=" + cfg.seenTips);
					dev.lyricraft.hud.Tips.TESTING = true;
				});
				return;
			}
			if (mode.equals("bossbar")) {
				// Edit style hides boss bars (dragon, wither, raids) and the scoreboard while a song plays
				go(ctx, world, Biomes.MEADOW, 0f);
				server.runCommand("time set 6000");
				server.runCommand("bossbar add lyricraft:test \"Ender Dragon\"");
				server.runCommand("bossbar set lyricraft:test players @a");
				server.runCommand("scoreboard objectives add kills dummy \"Kills\"");
				server.runCommand("scoreboard objectives setdisplay sidebar kills");
				server.runCommand("scoreboard players set @a kills 7");
				ctx.runOnClient(mc -> {
					cfg.editCinematic = Config.Cinematic.OFF;
					cfg.showNowPlaying = false;
					cfg.style = Config.Style.ECHOES;
				});
				String[] song = {"Believer", "Imagine Dragons"};
				start(ctx, mod, song, lyrics);
				play(ctx, mod, song, lyrics, 2, 40);
				ctx.takeScreenshot(tag + "bossbar-0-echoes");
				ctx.runOnClient(mc -> cfg.style = Config.Style.EDIT);
				play(ctx, mod, song, lyrics, 3, 40);
				ctx.runOnClient(mc -> System.out.println("[bossbar-test] editPlaying=" + mod.editPlaying()));
				ctx.takeScreenshot(tag + "bossbar-1-edit");
				return;
			}
			if (mode.equals("elytra")) {
				elytra(ctx, world, mod, cfg, lyrics, tag);
				return;
			}
			if (mode.equals("fly")) {
				fly(ctx, world, mod, cfg, lyrics, tag);
				return;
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

	/**
	 * Flying over something built while a song plays, then running across open ground: the
	 * camera should film it all by itself (chase, side, drone, front, and an orbit round the build).
	 */
	private static void fly(ClientGameTestContext ctx, TestSingleplayerContext world, LyricraftClient mod, Config cfg, Lyrics lyrics, String tag) {
		TestServerContext server = world.getServer();
		go(ctx, world, Biomes.MEADOW, 0f);
		server.runCommand("time set 11600");
		int[] at = ctx.computeOnClient(mc -> new int[]{mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()});
		// a tower and a little house, 40 blocks north
		int bx = at[0], by = at[1], bz = at[2] - 40;
		tower(server, bx, by, bz);
		ctx.waitTicks(40);

		ctx.runOnClient(mc -> {
			mc.player.getAbilities().flying = true;
			cfg.style = Config.Style.EDIT;
			cfg.editCinematic = Config.Cinematic.FULL;
			cfg.showNowPlaying = false;
		});
		String[] song = {"Believer", "Imagine Dragons"};
		start(ctx, mod, song, lyrics);
		play(ctx, mod, song, lyrics, 2, 0);

		// fly in from the south, circle the tower, fly off; a frame every second
		double cx = bx + 0.5, cz = bz + 0.5, alt = by + 14;
		double[] pos = {cx, alt, at[2] + 10.5};
		int shot = 0;
		for (int t = 0; t < 420; t++) {
			double x, y = alt, z, yaw;
			if (t < 90) { // straight in, 9 blocks a second
				x = cx;
				z = at[2] + 10.5 - t * 0.45;
				yaw = 180;
			} else if (t < 330) { // round the tower
				double a = Math.toRadians(90 + (t - 90) * 1.5);
				x = cx + Math.cos(a) * 22;
				z = cz + Math.sin(a) * 22;
				yaw = Math.toDegrees(Math.atan2(-(-Math.sin(a)), Math.cos(a)));
				y = alt + 4 * Math.sin((t - 90) / 40.0);
			} else { // and away
				x = pos[0] + 0.45;
				z = pos[2];
				yaw = -90;
			}
			pos[0] = x;
			pos[1] = y;
			pos[2] = z;
			float fy = (float) yaw;
			double fx = x, fyy = y, fz = z;
			ctx.runOnClient(mc -> {
				var pl = mc.player;
				pl.setDeltaMovement(0, 0, 0);
				pl.setPos(fx, fyy, fz);
				pl.setYRot(fy);
				pl.yRotO = fy;
				pl.setXRot(8f);
				pl.xRotO = 8f;
			});
			ctx.waitTicks(1);
			if (t % 20 == 10) ctx.takeScreenshot(tag + "fly-" + String.format("%02d", ++shot));
		}

		// on foot: run across the meadow
		ctx.runOnClient(mc -> mc.player.getAbilities().flying = false);
		go(ctx, world, Biomes.MEADOW, 0f);
		double[] p0 = ctx.computeOnClient(mc -> new double[]{mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getYRot()});
		double r = Math.toRadians(p0[3]);
		for (int t = 0; t < 120; t++) {
			double x = p0[0] - Math.sin(r) * t * 0.28, z = p0[2] + Math.cos(r) * t * 0.28;
			ctx.runOnClient(mc -> {
				var pl = mc.player;
				int gy = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
				pl.setPos(x, gy, z);
			});
			ctx.waitTicks(1);
			if (t % 20 == 10) ctx.takeScreenshot(tag + "run-" + (t / 20 + 1));
		}
		ctx.runOnClient(mc -> {
			mod.showDemo(null, null);
			CoverArt.showDemo(null, null);
		});
	}

	/** A stone-brick tower with windows, a plank roof and lanterns, and a little plank house next to it. */
	private static void tower(TestServerContext server, int bx, int by, int bz) {
		cmd(server, "fill %d %d %d %d %d %d stone_bricks", bx - 5, by - 1, bz - 5, bx + 5, by - 1, bz + 5);
		cmd(server, "fill %d %d %d %d %d %d stone_bricks hollow", bx - 4, by, bz - 4, bx + 4, by + 16, bz + 4);
		for (int y = by + 3; y <= by + 13; y += 5) {
			cmd(server, "fill %d %d %d %d %d %d glass_pane", bx - 1, y, bz - 4, bx + 1, y + 2, bz - 4);
			cmd(server, "fill %d %d %d %d %d %d glass_pane", bx - 1, y, bz + 4, bx + 1, y + 2, bz + 4);
			cmd(server, "fill %d %d %d %d %d %d glass_pane", bx - 4, y, bz - 1, bx - 4, y + 2, bz + 1);
			cmd(server, "fill %d %d %d %d %d %d glass_pane", bx + 4, y, bz - 1, bx + 4, y + 2, bz + 1);
		}
		cmd(server, "fill %d %d %d %d %d %d dark_oak_planks", bx - 5, by + 17, bz - 5, bx + 5, by + 17, bz + 5);
		cmd(server, "fill %d %d %d %d %d %d dark_oak_planks", bx - 3, by + 18, bz - 3, bx + 3, by + 18, bz + 3);
		cmd(server, "fill %d %d %d %d %d %d dark_oak_planks", bx - 1, by + 19, bz - 1, bx + 1, by + 19, bz + 1);
		for (int[] c : new int[][]{{-5, -5}, {5, -5}, {-5, 5}, {5, 5}}) cmd(server, "setblock %d %d %d lantern", bx + c[0], by + 18, bz + c[1]);
		cmd(server, "fill %d %d %d %d %d %d oak_planks hollow", bx + 9, by, bz - 3, bx + 17, by + 5, bz + 4);
		cmd(server, "fill %d %d %d %d %d %d glass_pane", bx + 12, by + 2, bz - 3, bx + 14, by + 3, bz - 3);
		cmd(server, "fill %d %d %d %d %d %d spruce_planks", bx + 8, by + 6, bz - 4, bx + 18, by + 6, bz + 5);
	}

	/**
	 * An elytra flight at real elytra speed (35 blocks a second) from high up: a long glide in,
	 * a dive past the tower, a climb and a banking turn, while a song plays.
	 */
	private static void elytra(ClientGameTestContext ctx, TestSingleplayerContext world, LyricraftClient mod, Config cfg, Lyrics lyrics, String tag) {
		TestServerContext server = world.getServer();
		go(ctx, world, Biomes.MEADOW, 0f);
		server.runCommand("time set 11800");
		int[] at = ctx.computeOnClient(mc -> new int[]{mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()});
		int bx = at[0], by = at[1], bz = at[2] - 40;
		tower(server, bx, by, bz);
		server.runCommand("item replace entity @a armor.chest with elytra");
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a resistance 999 10 true");
		double cx = bx + 0.5, cz = bz + 0.5;
		// start 140 blocks south, 60 up
		double[] p = {cx + 10, by + 60, cz + 140};
		server.runCommand(String.format("tp @a %.1f %.1f %.1f 180 10", p[0], p[1], p[2]));
		ctx.waitTicks(60);
		ctx.runOnClient(mc -> {
			cfg.style = Config.Style.EDIT;
			cfg.editCinematic = Config.Cinematic.FULL;
			cfg.showNowPlaying = false;
		});
		server.runOnServer(s -> s.getPlayerList().getPlayers().forEach(net.minecraft.world.entity.player.Player::startFallFlying));
		ctx.runOnClient(mc -> mc.player.startFallFlying());
		String[] song = {"Believer", "Imagine Dragons"};
		start(ctx, mod, song, lyrics);
		play(ctx, mod, song, lyrics, 2, 0);

		double speed = 1.75; // blocks a tick
		double yaw = 180, pitch;
		int shot = 0;
		for (int t = 0; t < 300; t++) {
			double dy;
			if (t < 70) dy = -0.15;                 // long glide in
			else if (t < 120) dy = -0.6;            // dive towards the tower
			else if (t < 170) dy = 0.7;             // pull up past it
			else dy = 0.05;
			if (t >= 170) yaw -= 1.2;               // bank into a turn
			pitch = -Math.toDegrees(Math.atan2(dy, speed));
			double r = Math.toRadians(yaw);
			p[0] += -Math.sin(r) * speed;
			p[2] += Math.cos(r) * speed;
			p[1] += dy;
			double fx = p[0], fy = p[1], fz = p[2];
			float fyaw = (float) yaw, fpitch = (float) pitch;
			double vx = -Math.sin(r) * speed, vz = Math.cos(r) * speed, vy = dy;
			ctx.runOnClient(mc -> {
				var pl = mc.player;
				pl.setPos(fx, fy, fz);
				pl.setDeltaMovement(vx, vy, vz);
				pl.setYRot(fyaw);
				pl.yRotO = fyaw;
				pl.setXRot(fpitch);
				pl.xRotO = fpitch;
				if (!pl.isFallFlying()) pl.startFallFlying();
			});
			ctx.waitTicks(1);
			if (t % 15 == 8) ctx.takeScreenshot(tag + "elytra-" + String.format("%02d", ++shot));
		}
		ctx.runOnClient(mc -> {
			mod.showDemo(null, null);
			CoverArt.showDemo(null, null);
		});
	}

	private static void cmd(TestServerContext server, String format, Object... args) {
		server.runCommand(String.format(format, args));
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
