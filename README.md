# Lyricraft for Spotify

Lyrics from Spotify, right inside Minecraft. Play a song, and the words show up in time with the music.

There's no login and no setup. Drop the jar in your mods folder, open Spotify (the app or the web player) and play something. It's client side only, so it works on any server.

## Styles

Press **K** to switch styles, or **I** to jump straight into Edit and back.

- **Classic**: a lyric sheet above the hotbar.
- **Echoes**: my favourite. Every line stays floating in the world where you were looking, so you leave a trail of lyrics behind you. When you're sprinting or flying, the line waits up ahead.
- **Edit**: turns your game into one of those Minecraft lyric edits. See below.
- **Sky Writing, Orbit, Pop, Neon, Wave**: huge words in the sky, words circling you, and a few more.

It works in pretty much any language, including Greek, Korean, Japanese, Arabic, Hindi and Russian.

## Edit style

I went through a lot of the big lyric edits on TikTok and Reels, frame by frame, and tried to make the game do the same thing by itself.

- Lyrics slam onto whatever you're looking at as big 3D block letters, word by word.
- The camera films you: new angles on every line, quick cuts on the chorus, black bars. It keeps filming while you run, ride or fly an elytra. If you fly near something you built, it circles it.
- Words change the world around them: "fire" lights the letters, "rain" brings rain, "night" turns the sky starry. Only on your screen.
- About 470 popular edit songs get their own look and font. The list is in `src/main/resources/assets/lyricraft/edit_songs.txt` if you want to add one.
- The shots are clean: no hotbar, hand, minimaps or boss bars in the way.

Too much? Turn the cinematic shots off in the menu (**N**), under the Style tab. When a song hits its chorus, a little tip pops up to remind you about Edit style, once per song.

## Other stuff

- **Now Playing card**: album cover, song and progress bar. 5 looks, 7 themes, drag it wherever you want.
- **Vibe (V)**: the screen glows in the album's colours on every word.
- **Overlays (H)**: vinyl, cassette, VHS, lo-fi rain, confetti and more.
- **Friends**: other Lyricraft players get a green ♫ after their name, and you can see the line they're hearing above their head, plus their Echoes nearby. Only your song and current line are shared, only with people on the same server. You can switch all of this off in the Online tab.

## Timing

Lyricraft gets all the synced versions of a song from [LRCLIB](https://lrclib.net) and takes the middle of each line, so one bad version can't throw it off. It also waits a little for Bluetooth headphones. If a song still feels off, press **[** or **]** to move it by 0.1 s. It remembers that for next time.

## Keys

| Key | What it does |
|---|---|
| N | Settings |
| J | Lyrics on/off |
| K | Next style |
| I | Edit style on/off |
| V | Vibe |
| H | Overlay |
| [ / ] | Lyrics earlier / later |

You can change any of them in Options → Controls → Key Binds → Lyricraft.

## How it knows what's playing

It never touches your Spotify account. It reads what's playing the same way your media keys do: through Windows' media controls (a small PowerShell script saved in `config/lyricraft/`, so you can read it), through the Spotify app on macOS, or through `playerctl` on Linux. The only thing sent out is the song's title, artist, album and length, to LRCLIB.

## Anonymous stats

To see what people actually use and what breaks, Lyricraft sends a small report about once an hour (and when you close the game). It has no name, no account, no install id, and the IP isn't kept. The server only keeps daily totals, for 120 days. What's in it:

- counts: songs played, time in each style, how often the Edit tip shows and how often someone presses I after it, cinematic shots turned off or on, timing nudges, and errors (lyrics download, reading what's playing, online connection)
- once a day: the Lyricraft and Minecraft version, Windows, Mac or Linux, and which of a few big mods you have (Sodium, Iris, minimaps...)
- song names only for songs where no lyrics were found or you fixed the timing, so they can be added to LRCLIB. Never what you listen to otherwise

You get a one-time line in chat about it. Turn it off with **Send anonymous stats** (or **Online features**) in the Online tab.

## FAQ

**"No lyrics found"?** LRCLIB doesn't have every song yet, but you can add missing ones on their site.

**Sodium and Iris?** Both work, with or without shaders.

**Will a server know?** No, it all runs on your side.

## You need

Minecraft 26.3, Fabric Loader 0.20.1+, Fabric API. Mod Menu is optional.

---

Not affiliated with Spotify. Lyrics come from LRCLIB and belong to their owners.
