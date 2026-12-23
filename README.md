# CyTube APK

**A native CyTube client for Android, Android TV and Amazon Fire TV.**

Watch videos in sync with others, chat in real time, add to the playlist and use channel emotes, in a real Android app rather than the CyTube website wrapped in a WebView. It adapts to phones, tablets and TVs.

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

* **In sync with the room**, within a tolerance you set. Small drift is corrected by playing slightly faster or slower, not by jumping. Turn off **Stay in sync** to watch your own picks from the playlist instead.
* **Native playback** for YouTube, direct files, HLS, Google Drive, Streamable and PeerTube. Dailymotion, Vimeo, Odysee and custom embeds play in their own players inside the app, and anything else, such as Twitch, in Compatibility View (the full CyTube page).
* **YouTube without ads**, in the app's own player. Live streams, and videos it can't get, play in YouTube's embedded player instead.
* **Subtitles** from the **CC** button. Turn them on and they stay on for the next video.
* **DTS, Dolby Digital and Dolby TrueHD audio**, even on devices that can't decode it.
* **Quality** that suits your connection, stepping down if playback stalls and back up when it can.
* **On a phone:** picture-in-picture (turn it on in Settings), **Lights down** in the ⋮ menu to dim everything but the video, and background play: leave the app or turn the screen off and the video carries on for as long as Android allows, on some phones only a few minutes.

### Chat

* The channel's emotes and their effects (`/reverse`, `/rainbow`, `/overlay` and so on). Tap an emote in chat to reuse it.
* Messages that mention you are highlighted. A moderator's `/d` drink calls stand out in amber, with the count above the chat.
* `/me` and `/shout` look as they do on the website, and `/sp` hides a message until it's tapped (TVs show it).
* Private messages (phone): tap a PM's name to reply, or the mail icon in the user list to start one.
* Ignore someone with the block symbol by their name in the user list. Only you can tell.
* **Group messages** (Settings) puts messages in a row from one person under one name. TVs always do.

The chat button in the top bar puts chat over the video, in one of two ways (more on both in Settings):

* **Nico:** messages fly across it, Niconico style. All of each message, or just the emotes or the text.
* **Hybrid:** the whole chat down one side of the fullscreen video, to scroll, type and use emotes in. Messages fade after 15 seconds until you scroll, mentions glow blue, and **Hide chat** puts it away and counts what you miss.

### Channels

* Browse and join channels, with favorites, recently joined, passwords and guest access. Opens `cytu.be/r/<channel>` links.
* Add videos from a link (phone), with **Play next** if the channel allows it. Shorts, `youtu.be`, `t.co` and other shared links work as they are.
* Vote in polls, and to skip a video, where the channel lets you.
* The channel's own style, read from its CSS: name colours and flair, chat text colours, glows and moving text, backgrounds, falling snow, tints during events, and messages it hides.
* Tap the channel name to refresh chat and playback.

### Moderating

On a phone, moderators, admins and owners get the website's own tools, each only where the channel lets your rank use it:

* **People:** the gavel by a name in the user list (kick, mute, ban, rank, leader and more).
* **Playlist and polls:** the playlist's ⋮ menus, and opening and ending polls.
* **The channel:** **Moderation** in its ⋮ menu (channel options, notice, moderators, ban list, clear chat and more).

Chat commands such as `/kick` and `/ban` work too. Permissions, chat filters, emotes, the CSS and JS editors and the log are still on the website.

### Android TV / Fire TV

Works with a TV remote's D-pad. On the video:

| | In sync | In sync, with hybrid chat | Not in sync |
| --- | --- | --- | --- |
| **Up** | What's playing and what's next | What's playing and what's next | – |
| **Down** | Chat screen | Chat's message box | Playlist, to pick your own videos |
| **OK** | – | – | Play or pause |
| **Left**, **Right** | – | – | Skip 10 seconds (hold to keep going) |
| **Back** | Leave the channel | Hide chat, then leave the channel | Leave the channel |

* **Stay in sync** and **Show hybrid chat** (off by default) are in Settings. There's no chat when you're not in sync, and the remote's own play, rewind and fast-forward buttons work.
* In chat, **Left** goes to **CC** when the video has subtitles, then to the vote to skip when the channel lets you vote. **OK** on the message box opens the keyboard. **Up** or **Back** returns to the video.
* The square at the top of the chat screen turns Nico on.
* Chat text shows in the channel's colours, without glows or movement.
* When there's a new version, the home page says so beside the app's name.
* Phone only: adding videos, sending private messages, polls, the user list and the moderating tools.

---

## Download

Needs **Android 8.0 or newer**. A CyTube account is optional.

Download the APK from the [releases page](https://github.com/Hostu404/CyTube-APK/releases/latest), open it on your device and install it. You may need to allow installing apps from unknown sources.

**Android TV / Fire TV:** the easiest way is [Downloader](https://amzn.to/2Ihmizw) (search "Downloader" on the Fire TV Appstore). Turn on "Apps from Unknown Sources" for it under Settings → My Fire TV → Developer Options, then enter the direct link to the APK.

There's no Play Store or Amazon Appstore listing: this is a hobby project, distributed as an open-source APK.

---

## Privacy & Security

* **Your login.** Your password goes once, straight to your CyTube server, and is never stored. The app keeps only the session cookie it gets back: encrypted on the device if you stay logged in, otherwise in memory until the app closes. After you log out, the server still accepts that cookie until it expires or you change your password.
* **Compatibility View** gets the cookie too, and Android's WebView saves it unencrypted, as a browser does. Logging out removes it; if you didn't stay logged in, so does the app's next start.
* **The `ip-session` cookie** CyTube gives every visitor is kept, so a channel's wait for new visitors counts from your first visit. It holds your IP address and isn't tied to your account.
* **Channels.** Their CSS is only read, and their scripts are never run. The app loads only what the channel's own page would: its stylesheets, its background picture (**Channel backgrounds** in Settings) and the pictures its CSS puts by names.
* **YouTube.** The app's own player uses the anonymous visitor cookies YouTube hands out, as yt-dlp does, kept in memory only.
* **GitHub.** At most twice a day the app reads [`youtube-clients.json`](youtube-clients.json) from this repository, and looks for a new version and news ([`alerts.json`](alerts.json)). Nothing about you is sent.
* **Your home network is off limits.** Nothing a channel links to can make the app connect to your router, a NAS, other devices at home or the phone itself, so a video hosted at home won't play. A proxy you use still works.

---

## Current limitations

* Some media sources play better than others, and some sync edge cases remain.
* Odysee videos need a tap on their play button to start, and don't follow the leader skipping to a new point until you rejoin the channel.
* If you switch channels very quickly, CyTube may briefly refuse the connection. The app connects again by itself.
* YouTube in the app's own player works only as long as YouTube keeps handing out streams the way the app asks for them. When it stops, YouTube videos play in YouTube's embedded player.
* A channel's page layout, fonts and screen-size (`@media`) rules are left out.

## Reporting a problem

[**Open an issue →**](https://github.com/Hostu404/CyTube-APK/issues)

Say which device, Android version and app version you have, the channel if it matters, what happened, what you expected, and how to make it happen again. Screenshots and logs help.

---

## For developers

Built with Kotlin, Jetpack Compose and Media3. Every library and its version is in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

```bash
git clone https://github.com/Hostu404/CyTube-APK.git
cd CyTube-APK
./gradlew assembleRelease
```

On Windows that's `.\gradlew assembleRelease`. Or open it in an Android Studio that supports Android Gradle plugin 9.4. It needs the Android SDK platform for API 37.1 and JDK 17 or newer (with only a newer one, Gradle downloads a JDK 17 for itself). Release builds are signed only if you add a `keystore.properties` file (see [`keystore.properties.example`](keystore.properties.example)).

**YouTube.** The app asks YouTube for a video's stream the way [yt-dlp](https://github.com/yt-dlp/yt-dlp) does, as one of YouTube's own apps (a "client"). Which one is in [`youtube-clients.json`](youtube-clients.json), which the **YouTube clients** workflow updates daily from yt-dlp. To turn the app's own YouTube player off, set `"enabled"` to `false` in that file: phones pick it up within 12 hours, and the workflow leaves it off until you set it back to `true`. Search Logcat for `CyTubeYouTube` to see why a video fell back to YouTube's player.

**Watch.** This workflow emails you when a channel in [`.github/watch.json`](.github/watch.json) uses a notable effect the app doesn't show yet, and when YouTube stops working in the app's own player or works again. The top of [`watch.yml`](.github/workflows/watch.yml) lists the mail settings it needs.

---

## Credits

This app exists because of [CyTube](https://github.com/calzoneman/sync) itself: its sync logic, emote handling and protocol are a port of what CyTube's own client and server already do. It also depends on [Jetpack Compose](https://developer.android.com/jetpack/compose), [Media3/ExoPlayer](https://developer.android.com/media/media3), the [Socket.IO Java client](https://github.com/socketio/socket.io-client-java), [OkHttp](https://square.github.io/okhttp/), [Jsoup](https://jsoup.org/), [Coil](https://coil-kt.github.io/coil/), [NextLib](https://github.com/anilbeesetti/nextlib) and [FFmpeg](https://ffmpeg.org/) (audio a device can't decode itself), and [yt-dlp](https://github.com/yt-dlp/yt-dlp) (how it asks YouTube for a stream).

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
