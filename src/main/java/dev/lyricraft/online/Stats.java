package dev.lyricraft.online;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.lyricraft.Config;
import dev.lyricraft.LyricraftClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Anonymous usage stats, to see what people actually use and what breaks.
 *
 * Counts add up in memory and go out about once an hour (and when the game closes) to the
 * Lyricraft online service, which only keeps daily totals. A report has no name, no account and
 * no install id. Song names are only sent for songs with no lyrics found or where you fixed the
 * timing, never what you listen to otherwise. Off with "Send anonymous stats" or "Online features"
 * in the Online tab.
 */
public final class Stats {
	private Stats() {}

	private static final long SEND_EVERY_MS = 60 * 60 * 1000L;
	private static final int SONGS_PER_REPORT = 20;
	/** Mods worth knowing about for compatibility (only their names, and only these). */
	private static final String[] MODS = {"sodium", "iris", "xaerominimap", "journeymap", "voxelmap", "essential",
			"distanthorizons", "voxy", "nvidium", "immediatelyfast", "modmenu", "replaymod", "flashback", "voicechat", "jade", "minihud"};

	/** Off in the automated tests, unless a test points it at the local test service. */
	public static boolean TESTING = FabricLoader.getInstance().isModLoaded("lyricraft-gametest");

	private static final Map<String, Long> counts = new ConcurrentHashMap<>();
	private static final List<String[]> notFound = new ArrayList<>(), nudged = new ArrayList<>();
	private static final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
	private static long lastSent = System.currentTimeMillis();
	private static long tipAt = -1;
	private static int tick;

	public static void count(String name) {
		add(name, 1);
	}

	public static void add(String name, long n) {
		if (n > 0) counts.merge(name, n, Long::sum);
	}

	/** The Edit tip just showed: pressing the Edit key soon after counts as the tip working. */
	public static void tipShown() {
		count("tip_shown");
		tipAt = System.currentTimeMillis();
	}

	public static void editKey() {
		count("edit_key");
		if (tipAt > 0 && System.currentTimeMillis() - tipAt < 30_000) {
			count("tip_pressed");
			tipAt = -1;
		}
	}

	public static synchronized void noLyrics(String title, String artist) {
		addSong(notFound, title, artist);
	}

	public static synchronized void nudged(String title, String artist) {
		addSong(nudged, title, artist);
	}

	private static void addSong(List<String[]> list, String title, String artist) {
		if (title == null || title.isBlank() || list.size() >= SONGS_PER_REPORT) return;
		for (String[] s : list) if (s[0].equals(title) && s[1].equals(artist == null ? "" : artist)) return;
		list.add(new String[]{title, artist == null ? "" : artist});
	}

	/** Every client tick: time in each style while lyrics are on screen, and the hourly send. */
	public static void tick(Config cfg, boolean showing) {
		if (++tick % 20 == 0 && showing && cfg.enabled) add("seconds_" + cfg.style.name(), 1);
		if (System.currentTimeMillis() - lastSent > SEND_EVERY_MS) send(cfg, false);
	}

	public static boolean enabled(Config cfg) {
		return !TESTING && cfg.online && cfg.sendStats;
	}

	/** Sends what has added up (in the background, or waiting a few seconds when the game closes). */
	public static void send(Config cfg, boolean wait) {
		lastSent = System.currentTimeMillis();
		if (!enabled(cfg)) {
			clear();
			return;
		}
		String base = cfg.onlineServer == null ? "" : cfg.onlineServer.trim();
		if (!base.startsWith("https://") && !base.startsWith("http://")) return;
		if (base.endsWith("/")) base = base.substring(0, base.length() - 1);

		String today = LocalDate.now().toString();
		boolean newDay = !today.equals(cfg.statsDay);
		JsonObject report;
		Map<String, Long> sent;
		synchronized (Stats.class) {
			if (counts.isEmpty() && notFound.isEmpty() && nudged.isEmpty() && !newDay) return;
			sent = new java.util.HashMap<>(counts);
			counts.clear();
			report = build(sent, newDay);
			notFound.clear();
			nudged.clear();
		}
		if (newDay) {
			cfg.statsDay = today;
			cfg.save();
		}
		HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/stats"))
				.timeout(Duration.ofSeconds(wait ? 4 : 15))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(report.toString()))
				.build();
		var future = http.sendAsync(req, HttpResponse.BodyHandlers.discarding()).whenComplete((res, err) -> {
			if (err != null || res.statusCode() >= 500) sent.forEach(Stats::add); // try again next time
		});
		if (wait) {
			try {
				future.get(4, java.util.concurrent.TimeUnit.SECONDS);
			} catch (Exception ignored) {
				// closing anyway
			}
		}
	}

	private static JsonObject build(Map<String, Long> sent, boolean newDay) {
		JsonObject r = new JsonObject();
		JsonObject c = new JsonObject();
		sent.forEach(c::addProperty);
		r.add("counts", c);
		r.add("not_found", songs(notFound));
		r.add("nudged", songs(nudged));
		if (newDay) {
			r.addProperty("newDay", true);
			r.addProperty("version", LyricraftClient.VERSION);
			r.addProperty("mc", SharedConstants.getCurrentVersion().name());
			String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
			r.addProperty("os", os.contains("win") ? "windows" : os.contains("mac") ? "mac" : "linux");
			JsonArray mods = new JsonArray();
			for (String m : MODS) if (FabricLoader.getInstance().isModLoaded(m)) mods.add(m);
			r.add("mods", mods);
		}
		return r;
	}

	private static JsonArray songs(List<String[]> list) {
		JsonArray a = new JsonArray();
		for (String[] s : list) {
			JsonObject o = new JsonObject();
			o.addProperty("t", s[0]);
			o.addProperty("a", s[1]);
			a.add(o);
		}
		return a;
	}

	private static synchronized void clear() {
		counts.clear();
		notFound.clear();
		nudged.clear();
	}

	/** For the tests: what would go out right now. */
	public static synchronized JsonObject peek() {
		return build(new java.util.HashMap<>(counts), true);
	}
}
