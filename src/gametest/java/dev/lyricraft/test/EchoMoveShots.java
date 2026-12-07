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

/**
 * Echoes while you're moving fast (like sprinting or in a boat): the line should stay ahead of
 * you instead of being left behind, and old lines should be gone soon after. Only runs with
 * LYRICRAFT_ECHOMOVE=1. Uses the made-up demo lyrics.
 */
public final class EchoMoveShots implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext ctx) {
		if (!"1".equals(System.getenv("LYRICRAFT_ECHOMOVE"))) return;
		LyricraftClient mod = LyricraftClient.get();
		Config cfg = mod.config;
		Lyrics lyrics = Lyrics.parseLrc(GalleryShots.LRC, GalleryShots.DURATION);
		ctx.getInput().resizeWindow(1600, 900);
		try (TestSingleplayerContext world = ctx.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(s -> s.setSeed("lyricraft")).create()) {
			world.getConnection().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("time set 6000");
			server.runCommand("weather clear 100000");
			server.runOnServer(s -> s.getPlayerList().getPlayers().forEach(pl -> pl.setGameMode(net.minecraft.world.level.GameType.CREATIVE)));
			int[] at = ctx.computeOnClient(mc -> new int[]{mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()});
			int x = at[0], y = at[1] + 40, z = at[2];
			// a long flat runway in the air, so nothing gets in the way
			server.runCommand(String.format("fill %d %d %d %d %d %d smooth_stone", x - 3, y - 1, z, x + 3, y - 1, z - 120));
			server.runCommand(String.format("fill %d %d %d %d %d %d air", x - 3, y, z, x + 3, y + 6, z - 120));
			server.runCommand(String.format("tp @a %d.5 %d %d.5 180 0", x, y, z));
			ctx.waitTicks(20);
			world.getConnection().waitForChunksRender();
			String pack = System.getenv("LYRICRAFT_SHADERPACK");
			if (pack != null && !pack.isBlank()) {
				ctx.runOnClient(mc -> EditShots.shaderPack(java.nio.file.Path.of(pack)));
				ctx.waitTicks(40);
				world.getConnection().waitForChunksRender();
			}
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(3);
				mc.options.bobView().set(false);
				mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
				mc.resizeGui();
				cfg.enabled = true;
				cfg.showNowPlaying = true;
				cfg.overlay = Config.Overlay.NONE;
				cfg.vibe = Config.Vibe.OFF;
				cfg.online = false;
				cfg.style = Config.Style.ECHOES;
				mc.player.getAbilities().flying = true;
			});
			MediaSnapshot song = track(lyrics.lines.get(2).startMs() - 300);
			CoverArt.showDemo(song.trackKey(), GalleryShots.cover());
			ctx.runOnClient(mc -> mod.showDemo(song, lyrics));
			ctx.waitTicks(10);

			// 8 blocks a second straight ahead (about boat speed), shots on the way
			int shot = 0;
			// blocks a tick: 0.4 is a boat, 1.75 an elytra with fireworks (LYRICRAFT_ECHOMOVE_SPEED)
			double step = Double.parseDouble(System.getenv().getOrDefault("LYRICRAFT_ECHOMOVE_SPEED", "0.4"));
			for (int t = 0; t < 160; t++) {
				ctx.runOnClient(mc -> {
					var pl = mc.player;
					pl.setDeltaMovement(0, 0, 0);
					pl.setPos(pl.getX(), pl.getY(), pl.getZ() - step);
				});
				ctx.waitTicks(1);
				if (t >= 40 && t % 10 == 0) ctx.takeScreenshot("echo-moving-" + (++shot));
			}
			// stop: the line stays where it is now
			ctx.waitTicks(30);
			ctx.takeScreenshot("echo-stopped");
			// a while later the old lines are gone and only the newest few remain
			ctx.waitTicks(200);
			ctx.takeScreenshot("echo-later");

			ctx.runOnClient(mc -> {
				mod.showDemo(null, null);
				CoverArt.showDemo(null, null);
			});
		}
	}

	private static MediaSnapshot track(long posMs) {
		return new MediaSnapshot("Spotify.exe", GalleryShots.TITLE, GalleryShots.ARTIST, "Demo", posMs, GalleryShots.DURATION, true, System.nanoTime());
	}
}
