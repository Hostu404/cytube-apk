# CyTube APK

**A native CyTube client for Android, Android TV and Amazon Fire TV.**

Watch videos in sync with others, chat in real time, add to the playlist and use channel emotes, as a real Android app rather than the CyTube website wrapped in a WebView. The interface adapts to phones, tablets and TVs.

[![Latest release](https://img.shields.io/github/v/release/Hostu404/cytube-apk?label=latest&sort=date)](https://github.com/Hostu404/cytube-apk/releases/latest)
[![Nightly](https://img.shields.io/github/release-date-pre/Hostu404/cytube-apk?label=nightly)](https://github.com/Hostu404/cytube-apk/releases/tag/nightly)
[![Nightly build](https://img.shields.io/github/actions/workflow/status/Hostu404/cytube-apk/nightly.yml?label=nightly%20build)](https://github.com/Hostu404/cytube-apk/actions/workflows/nightly.yml)
[![Tests](https://img.shields.io/github/actions/workflow/status/Hostu404/cytube-apk/ci.yml?branch=main&label=tests)](https://github.com/Hostu404/cytube-apk/actions/workflows/ci.yml)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)

[**Download the latest APK →**](https://github.com/Hostu404/CyTube-APK/releases/latest)

issues? try the latest code here:

[**Download the latest nightly build →**](https://github.com/Hostu404/cytube-apk/releases/tag/nightly) 

---

## Screenshots

<img width="1672" height="870" alt="image" src="https://github.com/user-attachments/assets/f840a2b7-d6c0-4ed5-9c22-4f6ff57851ed" />


---

## Why is CyTube APK?

https://youtube.com/watch?v=5hLWTEFZLZM

## Support

This is a hobby project, built and maintained in spare time. If you get some
use out of it:

**☕ [ko-fi.com/hostu](https://ko-fi.com/hostu)**

---

## Features

### Watching

* Playback stays in sync with the room, with an adjustable sync tolerance. Small drift is corrected by briefly speeding up or slowing down rather than jumping.
* Native playback for YouTube, direct files, HLS, Google Drive, Streamable and PeerTube
* YouTube in the app's own player: it goes into picture-in-picture and has no YouTube ads. Live streams, and any video the app can't get this way or that doesn't start, play in YouTube's own embedded player instead, by themselves. To always use YouTube's own player, turn off **Use native player for YouTube** in Settings
* Embedded playback for Dailymotion, Vimeo, Odysee, custom embeds (such as 8chan) and YouTube's live streams — the video plays inside the app while chat, playlist and sync stay native
* Compatibility View (the full CyTube page) as a fallback for sources neither can handle, such as Twitch
* Plays DTS, Dolby Digital and Dolby TrueHD audio (common in film rips) even on devices that can't decode it themselves, using built-in FFmpeg decoders
* For videos offered in several qualities, picks one your connection can handle, steps down if playback stalls and back up when it can
* Turn off "stay in sync" to watch your own picks from the playlist without affecting anyone else; it moves on to your next pick when one finishes
* Subtitles: the **CC** button turns on a video's subtitles and picks between them — a custom manifest's subtitle files, a Google Drive video's, YouTube's captions in your phone's language and English, or ones inside the stream. They stay off until you turn them on, and stay on for the next video once you have
* Fullscreen and mute toggle
* Lights down (phone): **Lights down** in the ⋮ menu dims everything around the video. Touch the screen to lift them a little for a moment; everything still works while dimmed
* Background play (phone): leave the app or turn the screen off and what's playing carries on, in the app's own player and in embeds alike (YouTube, 8chan streams and the rest), with no notification. A YouTube embed moves on to the room's next YouTube video in the background too. It lasts as long as Android lets the app run, which on some phones is only a few minutes

### Chat

* Real-time chat with custom channel emotes
* Messages that mention your name are highlighted
* Private messages (phone): tap a PM's name to reply, or the mail icon in the user list to start one
* Ignore: the block symbol by a name in the user list hides that person's chat and private messages, including what they've already said. Only you can tell. Unignore them there, or under **Ignored users** in Settings (phone)
* Tap an emote in chat to reuse it
* Channel emote effects: on channels that set them up, modifiers like `/reverse`, `/rainbow` or `/overlay` flip, tint, stack and animate the emote after them, in chat and the Niconico overlay, as on the website
* Niconico-style chat overlay across the video: pick **Nico** from the chat button in the top bar. In Settings under **Nico chat**, **Emotes only** flies just the emotes, **Text only** just the text, and **Emote opacity** makes the flying emotes see-through (10–100%)

### Hybrid chat

The channel's chat over fullscreen video, down one side, and fully usable: scroll back, type, use emotes and private messages. On a phone, pick **Hybrid** from the chat button in the top bar, and it shows whenever the video is fullscreen. On a TV, turn on **Show hybrid chat** in Settings (see Android TV below).

* Names and messages on one line with a soft shadow, so plenty of messages fit
* While it's up, the video itself can't be touched: a tap brings up the fullscreen controls (exit, the title, **Hide chat** and the message box) or puts them away, and Niconico comments don't fly
* **Fade old messages** (on by default): each message fades 15 seconds after it's posted, so older ones are already faded when chat opens, including the history you get when you join. Scroll the chat to bring them all back; they fade again 10 seconds after you stop
* A message that mentions you glows blue as it comes in
* **Hide chat** (or Back) puts it away and gives you the player back. **Show chat** brings it back with a count of what you missed, lit up blue if someone mentioned you and saying PM if a private message came
* The message box tucks itself away after 6 seconds with nothing typed. With a physical keyboard, just start typing and it goes into the message box
* Links show as plain text, so a stray tap can't open one
* In Settings under **Hybrid chat**: **Side** (left by default), **Opacity** (20–100%) and **Text size** (80–200%; emotes grow with the text)

### Channels

* Browse and join channels, with favorites and recently joined
* Add videos to the playlist from a link (phone), with **Play next** if the channel allows it. Links from your phone's share sheet work as they are: YouTube mobile, Shorts and `youtu.be` links, links pasted with a title around them, and short links like `t.co`
* Vote in polls; results stay visible after a poll closes
* User list, channel notice, password-protected channels and guest access
* The user list shows names in the channel's own rank colours
* The channel page uses CyTube's familiar Slate greys, toned down for comfortable viewing
* Tap the channel name to refresh chat and playback
* Opens `cytu.be/r/<channel>` links straight into the app

### Android TV / Fire TV

Works with a TV remote's D-pad. From the video, press **Down**:

* With "stay in sync" **on** (Settings), Down opens a full-screen chat view. When the video has subtitles, press **Left** from the Niconico square to reach the **CC** button. Press **Up** or **Back** to return to the video.
* With **Show hybrid chat** on as well (Settings, off by default), chat runs down one side of the video instead, and Down goes to its message box: **OK** opens the keyboard, **Left** reaches **CC** when the video has subtitles, and **Up** or **Back** returns to the video. **Back** on the video hides chat, leaving **↓ Show chat** with what's come in (blue for a mention, PM for a private message); **Down** brings it back, and **Back** again leaves the channel.
* With "stay in sync" **off**, the video is yours to control: **OK** plays and pauses, **Left** and **Right** skip back and forward 10 seconds (hold to keep going), and the remote's own play/pause, rewind and fast-forward buttons work too. A bar along the bottom shows where you are. Down opens a full-screen playlist for picking your own videos (chat isn't available in this mode): it opens on what's playing, **OK** plays an item and takes you back to the video, and the search box at the top only brings up the keyboard when you press **OK** on it. **Back** returns to the video.

Adding videos and sending private messages are phone-only.

---

## Download

Download the APK from the [releases page](https://github.com/Hostu404/CyTube-APK/releases/latest), open it on your device and install it. You may need to allow installing apps from unknown sources.

**Android TV / Fire TV:** the easiest way is [Downloader](https://amzn.to/2Ihmizw) (search "Downloader" on the Fire TV Appstore). Enter the direct link to the APK and it installs it for you. You'll need "Apps from Unknown Sources" turned on for Downloader, under Settings → My Fire TV → Developer Options.

There's no Play Store or Amazon Appstore listing — this is a hobby project, distributed as an open-source APK.

---

## Requirements

* **Android 8.0 (API 26) or newer**
* Internet connection
* A CyTube account is optional

---

## Privacy & Security

Your password is sent once, directly to your CyTube server, the same way the CyTube website logs in — it is never written to disk. Of your login, the app keeps only the signed session cookie the server returns: if you choose to stay logged in it's saved encrypted on your device, otherwise it's kept in memory until the app closes. If you open Compatibility View, the cookie is also given to Android's WebView so the CyTube page there (and its chat) is logged in too. WebView keeps it in its own cookie store, which it saves on the device unencrypted, as a browser does: so if you didn't choose to stay logged in, the app takes it back out of WebView the next time it starts, and WebView's data isn't carried over when you move to a new phone.

Logging out removes the cookie from the app and from WebView. CyTube has no way for an app to end a session on the server, so a copy of the cookie stays valid until it expires or you change your password.

The app also keeps the `ip-session` cookie CyTube gives anyone who opens a channel page: your IP address and when the server first saw it, signed by the server. The app shows it when joining a channel, so a channel that makes new visitors wait before they can chat or post links counts that wait from your first visit, instead of starting it again on every reconnect. It isn't tied to your account, so it stays when you log out.

Channels can style their page with their own CSS and scripts. The app reads a channel's CSS as plain data, for emote effects, name colours, chat text styles and its background picture, and it never runs a channel's scripts (it only reads them for a background picture or the stylesheets they add). On a phone it also fetches the stylesheets a channel imports or links, and, with **Channel backgrounds** on in Settings (the default), loads the channel's background picture: the same requests the channel's own page makes in a browser. Nothing else the CSS links to is loaded.

To play YouTube in its own player, the app opens a YouTube video's page once in a while (reading only the start of it), as a browser would, and sends the visitor cookies and visitor ID YouTube gives it with its requests for streams, as yt-dlp does. They're anonymous, kept in memory only for the app's own requests to YouTube, and gone when the app closes; YouTube's embedded player keeps its own cookies, as before.

Nothing a channel links to can make the app connect to your own network: videos (and wherever they redirect), PeerTube instances, emotes, stylesheets and embedded players are all refused if they point at your router, a NAS, another device at home, or the phone itself. A proxy your phone is set to use still works wherever it is. This also means a video on a server in your own home network won't play in the app.

The full source code is in this repository for anyone to inspect.

---

## Current limitations

* CyTube supports a huge range of media sources, and some play better than others.
* Some playback synchronisation edge cases remain.
* Odysee videos need a tap on their play button to start, and don't follow the leader skipping to a new point until you rejoin the channel.
* If you switch channels very quickly, CyTube may briefly refuse the connection ("Too many connections from your network"); the app waits a few seconds and connects again by itself.
* YouTube in the app's own player works only as long as YouTube keeps handing out streams the way the app asks for them. When it stops, YouTube videos play in YouTube's own embedded player, as they did before.

The app is actively being developed, so behaviour may change between releases.

---

## Reporting a problem

[**Open an issue →**](https://github.com/Hostu404/CyTube-APK/issues)

Please include:

* Device model, Android version and app version
* The CyTube channel, if relevant
* What you expected to happen, what actually happened, and steps to reproduce it

Screenshots or logs are useful when available.

---

## For developers

The project is split into separate parts for the CyTube connection, playback, chat and the app's UI.

Built with Kotlin 2.4, Jetpack Compose (BOM 2026.09) and Media3 1.11, on Android Gradle plugin 9.4 and Gradle 9.9, compiling against API 37. Every library and its version is listed in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

### Build from source

```bash
git clone https://github.com/Hostu404/CyTube-APK.git
```

Open the project in an Android Studio that supports Android Gradle plugin 9.4 and let Gradle sync, or build from the command line with `./gradlew assembleRelease` (`.\gradlew assembleRelease` on Windows). Building needs JDK 17 or newer and the Android SDK platform for API 37. The build itself runs on JDK 17: if that machine has only a newer one, Gradle downloads a JDK 17 the first time (into its own folder, `~/.gradle/jdks`).

Release builds are signed only if you add a `keystore.properties` file (see `keystore.properties.example`); without one, the project still builds unsigned.

### YouTube in the app's own player

The app asks YouTube's player API for a video's HLS stream the way [yt-dlp](https://github.com/yt-dlp/yt-dlp) does when it can't run YouTube's JavaScript: saying it's one of YouTube's own apps (a "client"). Which client, and the details it sends, come from [`youtube-clients.json`](youtube-clients.json), which the app reads from this repository at most twice a day and keeps a copy of (with the values it was built with as a fallback). The **YouTube clients** workflow keeps that file up to date: once a day it installs the latest yt-dlp, copies the clients yt-dlp currently uses without JavaScript or a token, and commits the file only when they change. yt-dlp runs in a job of its own that can't change the repository; a second job, which runs nothing it downloads, checks what yt-dlp found against the app's own rules and commits only that file. If yt-dlp's data isn't as expected, the run fails and leaves the file alone, and GitHub emails you. If yt-dlp has no such client any more, the file turns YouTube in the app's own player off.

To turn it off yourself, set `"enabled"` to `false` in the file on GitHub; phones pick it up within 12 hours, and the workflow leaves it off until you set it back to `true`. Either way, a video that can't be played natively plays in YouTube's embedded player, and after three in a row the app stops trying for an hour. Search Logcat for `CyTubeYouTube` to see why a video fell back.

---

## Credits

This app exists because of [CyTube](https://github.com/calzoneman/sync)
itself — all of the protocol behaviour here (sync logic, emote handling,
frame shapes) is a port of what CyTube's own client and server already do,
not something invented from scratch. It also depends on:

- [Jetpack Compose](https://developer.android.com/jetpack/compose) and
  [Media3/ExoPlayer](https://developer.android.com/media/media3) — UI and
  playback
- [Socket.IO (Java client)](https://github.com/socketio/socket.io-client-java) —
  the same realtime protocol the CyTube site itself speaks
- [OkHttp](https://square.github.io/okhttp/) — networking
- [Jsoup](https://jsoup.org/) — parsing/sanitising the HTML CyTube sends for
  chat, MOTDs, and polls
- [Coil](https://coil-kt.github.io/coil/) — image and animated-GIF loading
- [NextLib](https://github.com/anilbeesetti/nextlib) and [FFmpeg](https://ffmpeg.org/) —
  software audio decoders for formats a device can't play itself (DTS,
  Dolby Digital, TrueHD)
- [yt-dlp](https://github.com/yt-dlp/yt-dlp) — how the app asks YouTube for
  a stream follows yt-dlp, and the YouTube clients workflow copies its
  current client details

---

## License

CyTube APK is released under the **GNU General Public License v3.0**.

See [`LICENSE`](LICENSE) for the complete licence.

<!--
This city's sleeping like a soldier trapped inside of an iron lung
Machines can keep you breathing
But what happens when you find a new war's begun?
Flip a switch and turn it off; you won't be able to breathe
So either way you're a casualty
I've got this burning like my veins are filled with nothing but gasoline
And with a spark it's gonna be the biggest fire they've ever seen
Cut me down or let me run– either way it's all gonna burn
The only way that they'll ever learn
We've got to turn it off
Flip a switch
Light up the night!
There is a city that this darkness can't hide
There are the embers of a fire that's gone out
But I can still feel the heat on my skin
And this mess we're in, well you and I
Maybe you and I
We can still make it right
Maybe we can bring back the light
At the heart of the city there is a building that looks down over all there is
And the man in the tower controls it all without raising a single fist
It's like they gathered up the city, they sold it to the devil, and now
It's gone to hell and they wonder how
Well, a friend once told me men, they would follow any man who would turn the wheels
Now the wheels are spinning out of control
What would they do if we held them still?
If you destroy the working parts, what you'll get is a broken machine
A beacon of light from a burning screen
Light it up
Light up the night!
There is a city that this darkness can't hide
There are the embers of a fire that's gone out
But I can still feel the heat on my skin
And this mess we're in, well you and I
Maybe you and I
We can light up the night
We can light up the night
There is a city that this darkness can't hide
There are the embers of a fire that's gone out
But I can still feel the heat on my skin
And this mess we're in, well you and I
Maybe you and I
We can light up the night
There is a city that this darkness can't hide
There is a fire that will burn through the streets of the city
And we will stand in the light, we will stand in the light
You and I
Maybe you and I
Can bring back the light!
There is a city that this darkness can't hide
There is a fire that will burn through the streets of the city
And we will stand in the light, we will stand in the light
You and I
You and I
We'll bring back the light
-->
