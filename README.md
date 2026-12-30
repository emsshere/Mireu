<p align="center">
  <img src="docs/showcase/mireu.jpg" width="100%" alt="Mireu — Discord Rich Presence for Android" />
</p>

<h1 align="center">Mireu · B-1.0.0</h1>
<p align="center">
  Share what you watch, read and play on Discord from your Android phone or tablet.
</p>
<p align="center">
  <a href="https://github.com/emsshere/Mireu/releases/latest/download/Mireu.apk"><strong>Download Mireu.apk</strong></a> ·
  <a href="https://github.com/emsshere/Mireu/releases/latest">Release notes</a> ·
  <a href="https://discord.gg/YN63Vszd6J">Join Discord</a> ·
  <a href="https://github.com/emsshere/MireuTV">Android TV edition</a>
</p>

> **Public beta · Android 9+ · ARM64**  
> Mireu may miss an activity or show incorrect details. [Report a bug](https://github.com/emsshere/Mireu/issues) with your device, Android version and the steps that triggered it. Remove personal details from screenshots.

## What friends see

Browse in Nuvio, start an episode, then pause. Your Discord card changes with you. Friends can use **👀 FindIt** to look up the title.

<p align="center">
  <img src="docs/showcase/standard.jpg" width="48%" alt="Browsing Nuvio Standard" />
  <img src="docs/showcase/enhanced.jpg" width="48%" alt="Browsing Nuvio Enhanced" /><br/>
  <img src="docs/showcase/episode.jpg" width="48%" alt="Midori Days episode with playback progress and FindIt" />
  <img src="docs/showcase/paused.jpg" width="48%" alt="Paused episode with its position" />
</p>

## Supported apps

| App | Discord activity |
| --- | --- |
| Nuvio Standard & Enhanced | Browsing, posters, movie genres, episodes and playback progress |
| Stremio | Movies, seasons, episodes and pause position |
| YouTube | Video, creator, thumbnail and links to the video or channel |
| Mihon | Manga cover, chapter, page and reading time |
| Roblox | Mobile status, experience name, artwork, elapsed time and a game link when available |

<p align="center">
  <img src="docs/showcase/streaming.jpg" width="31%" alt="Streaming apps" />
  <img src="docs/showcase/reading.jpg" width="31%" alt="Mihon under Reading" />
  <img src="docs/showcase/gaming.jpg" width="31%" alt="Roblox under Gaming" />
</p>
<p align="center"><em>Phone screenshots from testing. The beta removes the idle “Ready to share” line.</em></p>

## Get started

1. Install [Mireu.apk](https://github.com/emsshere/Mireu/releases/latest/download/Mireu.apk). Android displays version **1.0.0** for this beta.
2. Follow setup, connect Discord and enable activity sharing in Discord. Grant the access Mireu requests for your chosen app.
3. Pick one app under **Apps**. For Nuvio, choose **Standard** or **Enhanced**. Disable any other Discord integration that publishes the same activity.
4. Tap **Start sharing** and open the selected app. Use **Activity → Customize presence** to edit the text, artwork and buttons. Check links from another Discord account if they are hidden on your own profile.

Tap your avatar to manage the linked account. **Stop sharing** clears your activity. **Settings → Check for updates** shows the next release and its changes before Android asks you to install it.

### Roblox

Install and start [Shizuku](https://shizuku.rikka.app/guide/setup/), then authorize Mireu when prompted. Shizuku is required for automatic experience detection only. You may need to start it again after restarting Android.

Join a game to see its public experience link. Leaving returns to **On mobile** with browsing enabled. A brief switch to another app pauses sharing and can preserve the timer on return. Detection depends on the events Roblox exposes.

## Permissions and privacy

- Notification access gives Mireu access to media sessions. Usage access helps identify the foreground app. Background battery access helps sharing stay active.
- Accessibility can read visible information in supported apps, including Mihon chapters and YouTube titles. Roblox detection also uses Shizuku to check Roblox log events for public game IDs.
- Activity details go to Discord. Artwork and link lookups can send titles or identifiers to external services. Custom display text can still reveal the original title through artwork or links. Mihon’s content filter can miss titles.
- Browsing is enabled by default. Review your settings before sharing. Grant installation access to Mireu only if you want to install updates from the app.

## Build from source

Use JDK 17, Gradle 8.11.1, Android SDK 35 and Build Tools 35.0.0. Run `gradle assembleDebug` for the preview without Discord connectivity.

For Discord, obtain the official Android Discord Social SDK separately and put `discord_partner_sdk.aar` in the project root. Install NDK 28.2.13676358 and CMake 3.22.1, then run `gradle assembleRelease -Pdiscord`. Sign your own build separately. A differently signed build cannot update the official installation.

## Credits

Created by [emsshere](https://github.com/emsshere) · Discord **@imokosatou** · [Community](https://discord.gg/YN63Vszd6J)

Thanks to [Shizuku](https://shizuku.rikka.app/), the Discord Social SDK and the artwork and metadata providers listed in **Settings → Click me**. Mireu is an independent companion and is unaffiliated with Discord or the supported apps.
