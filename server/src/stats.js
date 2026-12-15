// Anonymous usage stats for Lyricraft.
//
// The mod sends a small report about once an hour (players can switch it off in the Online tab).
// A report has no name, no account id and no install id. The IP is only used, in memory, to stop
// one address from flooding reports, and is never written down. Everything is added into daily
// totals straight away, so single reports aren't kept either. Totals older than 120 days are deleted.
//
// GET /stats?key=... shows the totals. The key is a secret set with `wrangler secret put STATS_KEY`.

/** The only counters a report may add to. Anything else is ignored. */
const STYLES = ["CLASSIC", "ECHOES", "EDIT", "SKY", "ORBIT", "POP", "NEON", "WAVE"];
const COUNTERS = new Set([
	"songs_played", "lyrics_synced", "lyrics_plain", "lyrics_instrumental", "lyrics_not_found",
	"nudges", "tip_shown", "tip_pressed", "edit_key", "cinematic_off", "cinematic_on", "shots",
	"error_lyrics", "error_media", "error_online",
	...STYLES.map((s) => "seconds_" + s),
]);
/** Mods worth knowing about for compatibility (only these names are counted). */
const MODS = new Set(["sodium", "iris", "xaerominimap", "journeymap", "voxelmap", "essential", "distanthorizons",
	"voxy", "nvidium", "immediatelyfast", "modmenu", "replaymod", "flashback", "voicechat", "jade", "minihud"]);

const LIMITS = {
	reportBytes: 16_384, reportsPerIpPerHour: 12, songsPerReport: 20,
	maxCount: 100_000, namesPerDay: 3000, songsPerDay: 20_000, keepDays: 120,
};

export class Stats {
	constructor(ctx, env) {
		this.ctx = ctx;
		this.env = env;
		this.recent = new Map(); // ip -> { window, count }, in memory only
		ctx.blockConcurrencyWhile(async () => {
			const sql = ctx.storage.sql;
			sql.exec(`CREATE TABLE IF NOT EXISTS counts (day TEXT, name TEXT, value INTEGER, PRIMARY KEY (day, name))`);
			sql.exec(`CREATE TABLE IF NOT EXISTS songs (day TEXT, kind TEXT, artist TEXT, title TEXT, n INTEGER,
				PRIMARY KEY (day, kind, artist, title))`);
		});
	}

	async fetch(request) {
		const url = new URL(request.url);
		if (request.method === "POST") return this.report(request);
		if (request.method === "GET") return this.page(url);
		return new Response("Method not allowed", { status: 405 });
	}

	async report(request) {
		const ip = request.headers.get("CF-Connecting-IP") || "local";
		const now = Date.now();
		const r = this.recent.get(ip) || { window: now, count: 0 };
		if (now - r.window > 3_600_000) { r.window = now; r.count = 0; }
		if (++r.count > LIMITS.reportsPerIpPerHour) return new Response("Slow down", { status: 429 });
		this.recent.set(ip, r);
		if (this.recent.size > 50_000) this.recent.clear();

		const text = await request.text();
		if (text.length > LIMITS.reportBytes) return new Response("Too big", { status: 413 });
		let m;
		try {
			m = JSON.parse(text);
		} catch {
			return new Response("Bad report", { status: 400 });
		}
		if (!m || typeof m !== "object") return new Response("Bad report", { status: 400 });

		const day = new Date().toISOString().slice(0, 10);
		const sql = this.ctx.storage.sql;
		const names = sql.exec(`SELECT COUNT(*) AS n FROM counts WHERE day = ?`, day).one().n;
		const add = (name, value) => {
			const v = Math.floor(Number(value));
			if (!Number.isFinite(v) || v <= 0) return;
			// new names (versions, mods) stop being added once a day has a lot of them
			if (names >= LIMITS.namesPerDay && !COUNTERS.has(name) && name !== "reports" && name !== "installs") return;
			sql.exec(`INSERT INTO counts (day, name, value) VALUES (?, ?, ?)
				ON CONFLICT (day, name) DO UPDATE SET value = value + excluded.value`, day, name, Math.min(v, LIMITS.maxCount));
		};

		add("reports", 1);
		if (m.counts && typeof m.counts === "object") {
			for (const [k, v] of Object.entries(m.counts)) if (COUNTERS.has(k)) add(k, v);
		}
		// once a day per install: which versions and mods people play with (counts only)
		if (m.newDay === true) {
			add("installs", 1);
			if (typeof m.version === "string" && /^[0-9a-z.+-]{1,24}$/i.test(m.version)) add("version_" + m.version, 1);
			if (typeof m.mc === "string" && /^[0-9a-z.+-]{1,24}$/i.test(m.mc)) add("mc_" + m.mc, 1);
			if (typeof m.os === "string" && ["windows", "mac", "linux"].includes(m.os)) add("os_" + m.os, 1);
			if (Array.isArray(m.mods)) for (const mod of new Set(m.mods)) if (MODS.has(mod)) add("mod_" + mod, 1);
		}
		const songs = sql.exec(`SELECT COUNT(*) AS n FROM songs WHERE day = ?`, day).one().n;
		for (const kind of ["not_found", "nudged"]) {
			const list = Array.isArray(m[kind]) ? m[kind].slice(0, LIMITS.songsPerReport) : [];
			for (const s of list) {
				if (!s || typeof s.t !== "string" || typeof s.a !== "string") continue;
				const title = cleanText(s.t, 120), artist = cleanText(s.a, 120);
				if (!title) continue;
				if (songs >= LIMITS.songsPerDay) {
					// still count songs already on the list
					sql.exec(`UPDATE songs SET n = n + 1 WHERE day = ? AND kind = ? AND artist = ? AND title = ?`, day, kind, artist, title);
					continue;
				}
				sql.exec(`INSERT INTO songs (day, kind, artist, title, n) VALUES (?, ?, ?, ?, 1)
					ON CONFLICT (day, kind, artist, title) DO UPDATE SET n = n + 1`, day, kind, artist, title);
			}
		}
		const oldest = new Date(now - LIMITS.keepDays * 86_400_000).toISOString().slice(0, 10);
		sql.exec(`DELETE FROM counts WHERE day < ?`, oldest);
		sql.exec(`DELETE FROM songs WHERE day < ?`, oldest);
		return Response.json({ ok: true });
	}

	page(url) {
		const key = this.env.STATS_KEY;
		if (!key || url.searchParams.get("key") !== key) return new Response("Not found", { status: 404 });
		const days = Math.max(1, Math.min(120, Number(url.searchParams.get("days")) || 7));
		const from = new Date(Date.now() - (days - 1) * 86_400_000).toISOString().slice(0, 10);
		const sql = this.ctx.storage.sql;
		const total = {};
		for (const row of sql.exec(`SELECT name, SUM(value) AS v FROM counts WHERE day >= ? GROUP BY name`, from)) total[row.name] = row.v;
		const perDay = [...sql.exec(`SELECT day, SUM(CASE WHEN name = 'installs' THEN value ELSE 0 END) AS installs,
			SUM(CASE WHEN name = 'songs_played' THEN value ELSE 0 END) AS songs FROM counts WHERE day >= ? GROUP BY day ORDER BY day DESC`, from)];
		const top = (kind) => [...sql.exec(`SELECT artist, title, SUM(n) AS n FROM songs WHERE day >= ? AND kind = ?
			GROUP BY artist, title ORDER BY n DESC LIMIT 50`, from, kind)];
		if (url.searchParams.get("format") === "json") {
			return Response.json({ days, total, perDay, notFound: top("not_found"), nudged: top("nudged") });
		}
		const n = (k) => total[k] || 0;
		const styleSecs = STYLES.map((s) => [s, n("seconds_" + s)]);
		const allSecs = styleSecs.reduce((a, [, v]) => a + v, 0) || 1;
		const pct = (a, b) => (b ? Math.round((a / b) * 100) + "%" : "-");
		const list = (prefix) => Object.entries(total).filter(([k]) => k.startsWith(prefix))
			.sort((a, b) => b[1] - a[1]).map(([k, v]) => [k.slice(prefix.length), v]);
		const lyricsAll = n("lyrics_synced") + n("lyrics_plain") + n("lyrics_instrumental") + n("lyrics_not_found");
		const html = `<!DOCTYPE html><html><head><meta charset="utf-8"><title>Lyricraft stats</title>
<meta name="viewport" content="width=device-width, initial-scale=1">
<style>
body{font:15px/1.5 system-ui,sans-serif;max-width:880px;margin:32px auto;padding:0 16px;color:#1b1b1f;background:#fafafa}
h1{font-size:24px;margin:0 0 4px}h2{font-size:17px;margin:28px 0 8px}p.sub{color:#666;margin:0 0 20px}
.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(180px,1fr));gap:10px}
.tile{background:#fff;border:1px solid #e3e3e8;border-radius:10px;padding:12px 14px}
.tile b{display:block;font-size:22px;font-variant-numeric:tabular-nums}.tile span{color:#666;font-size:13px}
table{border-collapse:collapse;width:100%;background:#fff;border:1px solid #e3e3e8;border-radius:10px;overflow:hidden}
td,th{padding:6px 10px;border-bottom:1px solid #eee;text-align:left;font-variant-numeric:tabular-nums}th{background:#f3f3f6;font-weight:600}
td.r,th.r{text-align:right}.bar{height:8px;background:#1db954;border-radius:4px}
a{color:#1a7f45}
</style></head><body>
<h1>Lyricraft stats</h1>
<p class="sub">Last ${days} day${days === 1 ? "" : "s"} · <a href="?key=${encodeURIComponent(key)}&days=1">1 day</a> ·
<a href="?key=${encodeURIComponent(key)}&days=7">7 days</a> · <a href="?key=${encodeURIComponent(key)}&days=30">30 days</a> ·
<a href="?key=${encodeURIComponent(key)}&days=120">120 days</a></p>
<div class="grid">
${tile(n("installs"), "players (one per install per day, summed)")}
${tile(n("songs_played"), "songs played")}
${tile(Math.round(allSecs / 3600), "hours of lyrics on screen")}
${tile(pct(n("tip_pressed"), n("tip_shown")), `pressed I after the tip (${n("tip_pressed")} of ${n("tip_shown")})`)}
${tile(n("edit_key"), "times the Edit key was pressed")}
${tile(`${n("cinematic_off")} / ${n("cinematic_on")}`, "cinematic turned off / on")}
${tile(pct(n("lyrics_not_found"), lyricsAll), "songs with no lyrics found")}
${tile(n("nudges"), "timing nudges ([ and ])")}
</div>
<h2>Styles (time on screen)</h2>
<table><tr><th>Style</th><th class="r">Hours</th><th class="r">Share</th><th style="width:40%"></th></tr>
${styleSecs.sort((a, b) => b[1] - a[1]).map(([s, v]) => `<tr><td>${s}</td><td class="r">${(v / 3600).toFixed(1)}</td><td class="r">${pct(v, allSecs)}</td>
<td><div class="bar" style="width:${Math.round((v / allSecs) * 100)}%"></div></td></tr>`).join("")}</table>
<h2>Per day</h2>
<table><tr><th>Day</th><th class="r">Players</th><th class="r">Songs</th></tr>
${perDay.map((d) => `<tr><td>${d.day}</td><td class="r">${d.installs}</td><td class="r">${d.songs}</td></tr>`).join("")}</table>
<h2>Versions, Minecraft, systems and mods</h2>
<table><tr><th>What</th><th class="r">Players</th></tr>
${[...list("version_").map(([k, v]) => ["Lyricraft " + k, v]), ...list("mc_").map(([k, v]) => ["Minecraft " + k, v]),
	...list("os_"), ...list("mod_").map(([k, v]) => ["with " + k, v])].map(([k, v]) => `<tr><td>${esc(k)}</td><td class="r">${v}</td></tr>`).join("")}</table>
<h2>Errors</h2>
<table><tr><th>What</th><th class="r">Times</th></tr>
<tr><td>Lyrics download failed</td><td class="r">${n("error_lyrics")}</td></tr>
<tr><td>Couldn't read what's playing</td><td class="r">${n("error_media")}</td></tr>
<tr><td>Online connection failed</td><td class="r">${n("error_online")}</td></tr></table>
${songTable("Songs with no lyrics found (add them to LRCLIB)", top("not_found"))}
${songTable("Songs people had to fix the timing on", top("nudged"))}
</body></html>`;
		return new Response(html, { headers: { "Content-Type": "text/html; charset=utf-8", "Cache-Control": "no-store" } });
	}
}

function tile(value, label) {
	return `<div class="tile"><b>${esc(String(value))}</b><span>${esc(label)}</span></div>`;
}

function songTable(title, rows) {
	return `<h2>${esc(title)}</h2><table><tr><th>Song</th><th>Artist</th><th class="r">Times</th></tr>
${rows.length ? rows.map((r) => `<tr><td>${esc(r.title)}</td><td>${esc(r.artist)}</td><td class="r">${r.n}</td></tr>`).join("")
		: `<tr><td colspan="3">None yet</td></tr>`}</table>`;
}

function esc(s) {
	return String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
}

function cleanText(s, max) {
	return String(s)
		.replace(/§./gs, "")
		.replace(/[\u0000-\u001f\u007f-\u009f­؜ᅟᅠ᠎​-‏‪-‮⁠-⁯ㅤ﻿ﾠ￰-￿]/g, "")
		.replace(/\s+/g, " ")
		.trim()
		.slice(0, max);
}
