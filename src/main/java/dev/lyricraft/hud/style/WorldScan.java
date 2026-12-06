package dev.lyricraft.hud.style;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Looks around you for what's worth filming, about once a second while the Edit style is on:
 * something a player built (planks, glass, bricks, concrete, wool, stairs...) and which way the
 * land opens up. The camera then flies around the build and the lyrics land on its walls, so
 * flying over something you made turns into an edit of it without doing anything.
 * Only reads the tops of the blocks already loaded around you (a few hundred lookups).
 */
public final class WorldScan {
	private WorldScan() {}

	/**
	 * A build near you.
	 *
	 * @param center middle of it, at about half its height
	 * @param radius how wide it is (blocks from the middle)
	 * @param top    its highest point
	 * @param size   how many sampled spots had built blocks (bigger = more of a build)
	 */
	public record Build(Vec3 center, double radius, double top, int size) {}

	private static final int RANGE = 40, STEP = 3;
	/** At least this many built spots before it counts as a build (so a lone torch or path doesn't). */
	private static final int MIN_SIZE = 10;
	private static final Map<Block, Boolean> BUILT = new HashMap<>();

	private static Build build;
	/** Compass direction (degrees, Minecraft yaw) where the land drops away the most. */
	private static float openYaw;
	private static long lastScan;

	/** The build near you right now, or null. */
	public static Build build() {
		return build;
	}

	public static float openYaw() {
		return openYaw;
	}

	/** Scans again if it's been a second (cheap enough to call every frame). */
	static void tick(Minecraft mc) {
		long now = System.nanoTime();
		boolean fast = MovingShots.moving() && MovingShots.speed() > 15;
		if (now - lastScan < (fast ? 500_000_000L : 1_000_000_000L) || mc.level == null || mc.player == null) return;
		lastScan = now;
		Vec3 at = mc.player.position();
		if (MovingShots.moving()) {
			// on the move, look ahead along your path (further the faster you go): that's what's coming up
			Vec3 h = MovingShots.heading();
			at = at.add(new Vec3(h.x, 0, h.z).scale(Math.min(60, MovingShots.speed() * 1.2)));
			at = new Vec3(at.x, mc.player.getY(), at.z);
		}
		scan(mc.level, at);
	}

	static void clear() {
		build = null;
		lastScan = 0;
	}

	private static void scan(Level level, Vec3 at) {
		int px = (int) Math.floor(at.x), pz = (int) Math.floor(at.z);
		double sx = 0, sy = 0, sz = 0;
		int n = 0, minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
		double top = -1e9;
		float[] drop = new float[8];
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int dx = -RANGE; dx <= RANGE; dx += STEP) {
			for (int dz = -RANGE; dz <= RANGE; dz += STEP) {
				if (dx * dx + dz * dz > RANGE * RANGE) continue;
				int x = px + dx, z = pz + dz;
				if (!level.hasChunk(x >> 4, z >> 4)) continue;
				int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
				// the direction this spot is in, for the open-view check
				int sector = Math.floorMod(Math.round((float) Math.toDegrees(Math.atan2(-dx, dz)) / 45f), 8);
				drop[sector] += (float) (at.y - h);
				// a few blocks down from the top: walls and roofs, not just the very top block
				for (int dy = 1; dy <= 6; dy += 2) {
					pos.set(x, h - dy, z);
					if (built(level.getBlockState(pos))) {
						sx += x;
						sy += h - dy;
						sz += z;
						n++;
						minX = Math.min(minX, x);
						maxX = Math.max(maxX, x);
						minZ = Math.min(minZ, z);
						maxZ = Math.max(maxZ, z);
						top = Math.max(top, h);
						break;
					}
				}
			}
		}
		int best = 0;
		for (int i = 1; i < 8; i++) if (drop[i] > drop[best]) best = i;
		openYaw = best * 45f;
		if (n < MIN_SIZE) {
			build = null;
			return;
		}
		Vec3 c = new Vec3(sx / n + 0.5, sy / n, sz / n + 0.5);
		double radius = Math.max(6, Math.max(maxX - minX, maxZ - minZ) / 2.0);
		build = new Build(new Vec3(c.x, (c.y + top) / 2.0, c.z), radius, top, n);
	}

	/** Blocks people build with, not ones the world generates by itself. */
	static boolean built(BlockState s) {
		if (s.isAir()) return false;
		return BUILT.computeIfAbsent(s.getBlock(), b -> {
			String id = BuiltInRegistries.BLOCK.getKey(b).getPath().toLowerCase(Locale.ROOT);
			// things the world makes on its own, even if they look built (villages and ruins aside)
			if (id.contains("ore") || id.contains("leaves") || id.contains("log") && !id.contains("stripped")) return false;
			for (String t : new String[]{"planks", "glass", "brick", "concrete", "wool", "quartz", "polished", "stairs", "slab",
					"fence", "_wall", "door", "lantern", "torch", "chiseled", "smooth_", "cut_", "tiles", "carpet", "bookshelf",
					"copper", "purpur", "glowstone", "sea_lantern", "stripped", "lamp", "banner", "bed", "chain", "bars", "pane",
					"terracotta_", "glazed", "candle", "barrel", "crafting", "furnace", "chest", "scaffolding", "beacon", "end_rod"}) {
				if (id.contains(t) && !id.equals("smooth_basalt") && !id.contains("infested")) return true;
			}
			return false;
		});
	}
}
