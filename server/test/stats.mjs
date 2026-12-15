// Tests the anonymous stats against a local `npm run dev` (which sets STATS_KEY=test-key).
// Usage: node test/stats.mjs [http://127.0.0.1:8787]

const BASE = process.argv[2] || "http://127.0.0.1:8787";
let failed = 0;
const check = (ok, what) => {
	console.log((ok ? "ok: " : "FAIL: ") + what);
	if (!ok) failed++;
};
const post = (body) => fetch(BASE + "/stats", { method: "POST", headers: { "Content-Type": "application/json" }, body: typeof body === "string" ? body : JSON.stringify(body) });
const totals = async () => (await fetch(BASE + "/stats?key=test-key&days=1&format=json")).json();

const before = await totals();
const n = (t, k) => t.total[k] || 0;

let r = await post({
	counts: { songs_played: 3, tip_shown: 1, tip_pressed: 1, seconds_EDIT: 120, made_up_counter: 999, nudges: -5 },
	not_found: [{ t: "Some Song §cred", a: "Some Artist" }, { t: "", a: "nobody" }],
	nudged: [{ t: "Late Song", a: "Band" }],
	newDay: true, version: "1.3.6", mc: "26.3", os: "windows", mods: ["sodium", "iris", "some-secret-mod"],
});
check(r.status === 200, "a report is accepted");
const after = await totals();
check(n(after, "songs_played") - n(before, "songs_played") === 3, "counts add up");
check(n(after, "seconds_EDIT") - n(before, "seconds_EDIT") === 120, "style time adds up");
check(!("made_up_counter" in after.total), "unknown counters are ignored");
check(n(after, "nudges") === n(before, "nudges"), "negative counts are ignored");
check(n(after, "installs") - n(before, "installs") === 1, "newDay counts one install");
check(n(after, "mod_sodium") - n(before, "mod_sodium") === 1 && !("mod_some-secret-mod" in after.total), "only known mods are counted");
check(after.notFound.some((s) => s.title === "Some Song red" && s.artist === "Some Artist"), "no-lyrics songs are listed, colour codes stripped");
check(!after.notFound.some((s) => s.artist === "nobody"), "songs without a title are dropped");
check(after.nudged.some((s) => s.title === "Late Song"), "timing-fix songs are listed");

check((await post("not json")).status === 400, "bad json is refused");
check((await post("x".repeat(20000))).status === 413, "huge reports are refused");
check((await fetch(BASE + "/stats")).status === 404, "the totals page needs the key");
check((await fetch(BASE + "/stats?key=wrong")).status === 404, "a wrong key gets nothing");
const page = await fetch(BASE + "/stats?key=test-key");
const html = await page.text();
check(page.status === 200 && html.includes("Lyricraft stats") && html.includes("Some Song red"), "the totals page shows");

// one address can't flood it (12 an hour; 3 already used above, some may be left from earlier runs)
let limited = false;
for (let i = 0; i < 14 && !limited; i++) limited = (await post({ counts: {} })).status === 429;
check(limited, "too many reports from one address get slowed down");

console.log(failed ? `${failed} FAILED` : "ALL STATS CHECKS PASSED");
process.exit(failed ? 1 : 0);
