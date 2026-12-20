#!/usr/bin/env python3
"""Keeps an eye on what the app depends on, and emails what needs a look.
Python's standard library only. Run by .github/workflows/watch.yml:

  watch.py channels CONFIG STATE REPORT_DIR      (Mondays and Thursdays)
      Joins each channel the way the website does (anonymously), reads its CSS,
      the stylesheets it links, its notice and whether its script uses a known
      effect library, and looks for the notable effects the app doesn't show
      (see effects()): never small changes such as fonts, colours or layout.
      Each is reported once per channel, when it first shows up; if it goes
      away and comes back (next Christmas), it's reported again.

  watch.py youtube CLIENTS STATE REPORT_DIR      (every day)
      Asks YouTube for two long-lived public videos exactly as the app does,
      with the clients in CLIENTS (youtube-clients.json), and checks that a
      stream comes back and its first piece downloads. Reports once when the
      app's own player stops working (or is switched off), and once when it
      works again; a bot check on GitHub's servers isn't counted as either.

  watch.py mail REPORT_DIR...
      Emails the reports that have anything in them, as one email, with the
      SMTP account in the environment (MAIL_SERVER, MAIL_PORT, MAIL_USERNAME,
      MAIL_PASSWORD, MAIL_TO). Reads only the reports, as text.

The checks run with no secrets (all they read is from channels and YouTube).
Each report is plain text written for a person, or Claude, to read.
"""

import ipaddress
import json
import os
import re
import smtplib
import socket
import ssl
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from email.message import EmailMessage
from email.utils import formatdate, make_msgid
from http.cookiejar import CookieJar

SITE = 'https://cytu.be'
USER_AGENT = 'Mozilla/5.0 (compatible; channel-effects-watch)'
NAME = re.compile(r'[\w-]{1,30}')
MAX_SHEET_BYTES = 512 * 1024
MAX_SHEETS = 8
MAX_SCRIPT_BYTES = 1024 * 1024
MAX_SNIPPET = 1500
MAX_LISTED = 20
MAX_CODE_SAMPLES = 3
MAX_REPORT_CHARS = 150_000
JOIN_SECONDS = 20
PAUSE_SECONDS = 4

# ---- effects ----

# The page's big parts: an effect on one of these is one on the page itself.
PAGE_PART = re.compile(
    r'^(?:html|body|#wrap|#mainpage|#main|#chatwrap|#messagebuffer|#userlist|#videowrap|'
    r'#videowrap-header|#ytapiplayer|\.navbar|#motdwrap|#motdrow|#motd|#chatheader|#queue|'
    r'#pollwrap|#rightpane|#leftpane|#controlsrow|#playlistrow|#footer|footer|\.container)'
    r'(::?(?:before|after))?$'
)
# Text in chat with a class (a chat filter's), as the app reads one.
TEXT_CLASS = re.compile(
    r'^(?:(?:#messagebuffer|#chatwrap|#motd|#motdwrap|body|div|span|p)[ >])*'
    r'(?:span|font|strong|b|em|i|u|s|div|p|marquee|center|h1|h2|small|sup|sub)?\.([\w-]+)$'
)
# Icon and animation libraries' own classes (Font Awesome's .fa-spin, say):
# not a channel's effects.
LIBRARY_CLASS = re.compile(r'^(?:fa|fas|far|fab|glyphicon|bi|mdi|icon|ion|la|las|animate)(?:-|_|$)')
# A class on its own, as the app's snow reads one.
FLOAT_CLASS = re.compile(r'^(?:div|span|p|i)?\.([\w-]+)$')
MOVES = re.compile(r'transform|translate|rotate|scale|skew|\btop\s*:|\bleft\s*:|margin', re.I)
UNMIRRORED_FILTERS = ('blur(', 'invert(', 'brightness(', 'contrast(', 'drop-shadow(', 'opacity(')
SCRIPT_EFFECTS = ('snowstorm', 'snowfall', 'confetti', 'fireworks', 'particlesjs', 'particles.js', 'tsparticles')

TITLES = {
    'moving_text': 'moving text',
    'turned_text': 'turned or flipped text',
    'page_animation': 'an animated part of the page',
    'page_filter': 'a page filter the app doesn\'t mirror',
    'overlay': 'a decoration over the page',
    'floater': 'something floating over the page that the app doesn\'t show',
    'script_effect': 'an effect done by the channel\'s script',
}


def strip_comments(css):
    return re.sub(r'/\*.*?(\*/|$)', ' ', css, flags=re.S)


def matching_brace(text, start):
    """The index of the } closing the { at [start], minding strings."""
    depth = 0
    quote = None
    i = start
    while i < len(text):
        c = text[i]
        if quote:
            if c == '\\':
                i += 1
            elif c == quote:
                quote = None
        elif c in '"\'':
            quote = c
        elif c == '{':
            depth += 1
        elif c == '}':
            depth -= 1
            if depth == 0:
                return i
        i += 1
    return len(text)


def split_top(text, sep):
    """[text] split at [sep] outside brackets and quotes."""
    out, depth, quote, start = [], 0, None, 0
    for i, c in enumerate(text):
        if quote:
            if c == quote:
                quote = None
        elif c in '"\'':
            quote = c
        elif c in '([':
            depth += 1
        elif c in ')]':
            depth = max(0, depth - 1)
        elif c == sep and depth == 0:
            out.append(text[start:i])
            start = i + 1
    out.append(text[start:])
    return out


def declarations(body):
    decls = {}
    for part in split_top(body, ';'):
        prop, colon, value = part.partition(':')
        if colon and prop.strip():
            decls[prop.strip().lower()] = re.sub(r'\s*!\s*important\s*$', '', value.strip(), flags=re.I)
    return decls


def parse_css(css):
    """[css]'s rules (selectors, declarations, its text), @keyframes by name,
    and its @import addresses; rules inside @media and @supports included."""
    text = strip_comments(css)
    rules, keyframes, imports = [], {}, []

    def walk(start, end):
        i = start
        while i < end:
            if text[i].isspace() or text[i] == ';':
                i += 1
                continue
            brace = text.find('{', i, end)
            semi = text.find(';', i, end)
            if text[i] == '@' and semi != -1 and (brace == -1 or semi < brace):
                statement = text[i:semi]
                m = re.match(r'@import\s+(?:url\()?\s*["\']?([^"\')\s;]+)', statement, re.I)
                if m:
                    imports.append(m.group(1))
                i = semi + 1
                continue
            if brace == -1:
                return
            close = min(matching_brace(text, brace), end)
            prelude = text[i:brace].strip()
            inner = text[brace + 1:close]
            if prelude.startswith('@'):
                lowered = prelude.lower()
                if re.match(r'@(-\w+-)?keyframes\b', lowered):
                    name = prelude.split(None, 1)[1].strip() if ' ' in prelude else ''
                    if name:
                        keyframes[name] = text[i:close + 1]
                elif lowered.startswith(('@media', '@supports', '@layer')):
                    walk(brace + 1, close)
            else:
                selectors = [re.sub(r'\s*([>+~])\s*', r'\1', re.sub(r'\s+', ' ', s)).strip()
                             for s in split_top(prelude, ',')]
                rules.append((selectors, declarations(inner), text[i:close + 1].strip()))
            i = close + 1

    walk(0, len(text))
    return rules, keyframes, imports


def snippet(*parts):
    text = '\n'.join(p.strip() for p in parts if p and p.strip())
    return text if len(text) <= MAX_SNIPPET else text[:MAX_SNIPPET] + '\n/* … cut */'


def animation_names(decls, keyframes):
    names = set()
    for prop in ('animation', '-webkit-animation', 'animation-name', '-webkit-animation-name'):
        for token in re.split(r'[\s,]+', decls.get(prop, '')):
            if token in keyframes:
                names.add(token)
    return names


def last_compound(selector):
    return re.split(r'\s*[ >+~]\s*', selector.strip())[-1]


def effects(css, motd, script):
    """The notable effects in a channel's [css] (all its sheets), [motd] (its
    notice) and [script] that the app doesn't show, as {key: (kind, what, code)}."""
    rules, keyframes, _ = parse_css(css)
    found = {}

    def add(kind, key, what, code):
        found.setdefault(f'{kind}:{key}', (kind, what, code))

    # Classes pinned to the screen or placed over the page: decorations, never
    # chat text, whatever their animation does (snow falling, say).
    floats, placed = {}, set()
    for selectors, decls, text in rules:
        infinite = 'infinite' in ' '.join(decls.get(p, '') for p in (
            'animation', '-webkit-animation', 'animation-iteration-count', '-webkit-animation-iteration-count'))
        position = decls.get('position', '').strip().lower()
        for sel in selectors:
            fm = FLOAT_CLASS.match(sel)
            if fm:
                cls = fm.group(1)
                entry = floats.setdefault(cls, {'fixed': False, 'infinite': False, 'text': []})
                if position == 'fixed':
                    entry['fixed'] = True
                if infinite:
                    entry['infinite'] = True
                entry['text'].append(text)
            m = TEXT_CLASS.match(sel)
            if m and position in ('fixed', 'absolute'):
                placed.add(m.group(1))

    for selectors, decls, text in rules:
        animated = animation_names(decls, keyframes)
        for sel in selectors:
            m = TEXT_CLASS.match(sel)
            part = PAGE_PART.match(last_compound(sel))
            if m and not part and m.group(1) not in placed and not LIBRARY_CLASS.match(m.group(1)):
                cls = m.group(1)
                moving = [n for n in animated if MOVES.search(keyframes[n].split('{', 1)[1])]
                if moving:
                    add('moving_text', '.' + cls, f'chat text with the class .{cls} moves: its animation moves or turns it',
                        snippet(text, *(keyframes[n] for n in moving)))
                transform = decls.get('transform', '').strip().lower()
                if transform and transform != 'none':
                    add('turned_text', '.' + cls, f'chat text with the class .{cls} is turned, flipped or stretched',
                        snippet(text))
            if part:
                if animated:
                    add('page_animation', sel, f'{sel} is animated', snippet(text, *(keyframes[n] for n in animated)))
                filt = (decls.get('filter', '') + ' ' + decls.get('-webkit-filter', '')).lower()
                for fn in UNMIRRORED_FILTERS:
                    if fn in filt:
                        add('page_filter', f'{sel}:{fn[:-1]}', f'{sel} has the filter {fn[:-1]}()', snippet(text))
                if part.group(1):
                    content = decls.get('content', '').strip().lower()
                    pictured = 'url(' in content or 'url(' in decls.get('background', '') + decls.get('background-image', '')
                    if content not in ('', 'none', 'normal') and (pictured or animated):
                        add('overlay', sel, f'{sel} adds a decoration' + (' that moves' if animated else ' with a picture'),
                            snippet(text, *(keyframes[n] for n in animated)))

    # Falling or floating things: the app draws them from the notice's own
    # characters (see Snowfall in the app), so one with pictures, or whose
    # pieces the notice doesn't hold (made by a script), isn't shown.
    for cls, entry in floats.items():
        if not (entry['fixed'] and entry['infinite']):
            continue
        word = r'(?<![\w-])' + re.escape(cls) + r'(?![\w-])'
        glyph = re.search(
            r'<(\w+)[^>]*class=["\'][^"\']*' + word + r'[^"\']*["\'][^>]*>\s*([^<\s][^<]{0,7}?)\s*</\1>',
            motd or '')
        if glyph:
            continue
        where = 'pictures' if re.search(r'class=["\'][^"\']*' + word, motd or '') else 'pieces the notice doesn\'t hold (made by a script?)'
        add('floater', '.' + cls, f'.{cls} floats over the page, with {where}', snippet(*entry['text']))

    lowered = (script or '').lower()
    for word in SCRIPT_EFFECTS:
        at = lowered.find(word)
        if at != -1:
            add('script_effect', word, f'the channel\'s script uses "{word}"',
                snippet(script[max(0, at - 200):at + 300]))
    return found


# ---- reading channels ----

class Unreadable(Exception):
    pass


def public_address(url):
    """Whether [url] is https and its host is on the public internet."""
    parts = urllib.parse.urlsplit(url)
    if parts.scheme != 'https' or not parts.hostname:
        return False
    try:
        infos = socket.getaddrinfo(parts.hostname, parts.port or 443, proto=socket.IPPROTO_TCP)
    except OSError:
        return False
    return all(ipaddress.ip_address(info[4][0]).is_global for info in infos)


class PublicOnly(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        if not public_address(newurl):
            raise Unreadable(f'redirected to {newurl}')
        return super().redirect_request(req, fp, code, msg, headers, newurl)


OPENER = urllib.request.build_opener(PublicOnly)


def fetch(url, data=None, limit=4 * 1024 * 1024, timeout=30):
    if not public_address(url):
        raise Unreadable(f'not a public https address: {url}')
    headers = {'User-Agent': USER_AGENT}
    if data is not None:
        headers['Content-Type'] = 'text/plain;charset=UTF-8'
    request = urllib.request.Request(url, data=data.encode() if data is not None else None, headers=headers)
    with OPENER.open(request, timeout=timeout) as response:
        body = response.read(limit + 1)
    if len(body) > limit:
        raise Unreadable(f'over {limit} bytes: {url}')
    return body.decode('utf-8', 'replace')


def packets(payload):
    """An engine.io v4 polling payload's packets."""
    return [p for p in payload.split('\x1e') if p]


def join(name):
    """What channel [name] sends a visitor: its CSS, script, options and notice."""
    config = json.loads(fetch(f'{SITE}/socketconfig/{urllib.parse.quote(name)}.json'))
    server = next((s['url'] for s in config.get('servers', []) if s.get('secure')), None)
    if not server:
        raise Unreadable('no secure server')
    base = f'{server}/socket.io/?EIO=4&transport=polling'
    opened = next(iter(packets(fetch(base))), '')
    if not opened.startswith('0{'):
        raise Unreadable('no engine.io handshake')
    sid = json.loads(opened[1:])['sid']
    url = f'{base}&sid={urllib.parse.quote(sid)}'
    fetch(url, '40')
    got, joined, deadline = {}, False, time.monotonic() + JOIN_SECONDS
    try:
        while time.monotonic() < deadline and not {'channelCSSJS', 'channelOpts', 'setMotd'} <= got.keys():
            try:
                payload = fetch(url, timeout=JOIN_SECONDS)
            except Exception:
                # Quiet once what's needed has come (no notice sent, say): done.
                if 'channelCSSJS' in got:
                    break
                raise
            for packet in packets(payload):
                if packet == '2':
                    fetch(url, '3')
                elif packet.startswith('40') and not joined:
                    fetch(url, '42' + json.dumps(['joinChannel', {'name': name}]))
                    joined = True
                elif packet.startswith('42'):
                    try:
                        event = json.loads(packet[2:])
                    except ValueError:
                        continue
                    if event and event[0] == 'needPassword':
                        raise Unreadable('needs a password')
                    if event and event[0] in ('channelCSSJS', 'channelOpts', 'setMotd') and len(event) > 1:
                        got[event[0]] = event[1]
    finally:
        try:
            fetch(url, '41\x1e1')
        except Exception:
            pass
    if 'channelCSSJS' not in got:
        raise Unreadable('sent no CSS')
    return got


def linked_sheets(css, script, opts):
    """The addresses of the stylesheets a channel links (its External CSS,
    @imports and those its script adds), up to MAX_SHEETS."""
    urls = []
    external = str((opts.get('externalcss') if isinstance(opts, dict) else '') or '')
    if external:
        urls.append(external)
    urls += parse_css(css)[2]
    urls += re.findall(r'https://[^\s"\'()<>]+\.css\b', script or '')
    out = []
    for u in urls:
        u = u.strip()
        if u.startswith('//'):
            u = 'https:' + u
        if u.startswith('https://') and u not in out:
            out.append(u)
    return out[:MAX_SHEETS]


def read_channel(name):
    got = join(name)
    cssjs = got.get('channelCSSJS') if isinstance(got.get('channelCSSJS'), dict) else {}
    opts = got.get('channelOpts') if isinstance(got.get('channelOpts'), dict) else {}
    css, script = str(cssjs.get('css') or ''), str(cssjs.get('js') or '')
    # The script it links (External JS) as well, read as text, never run.
    external_js = str(opts.get('externaljs') or '').strip()
    if external_js.startswith('//'):
        external_js = 'https:' + external_js
    if external_js.startswith('https://'):
        try:
            script += '\n' + fetch(external_js, limit=MAX_SCRIPT_BYTES)
        except Exception:
            pass
    sheets = [css]
    for url in linked_sheets(css, script, opts):
        try:
            sheet = fetch(url, limit=MAX_SHEET_BYTES)
        except Exception:
            continue
        sheets.append(sheet)
        # One level of @imports in linked sheets too.
        for inner in parse_css(sheet)[2][:2]:
            full = urllib.parse.urljoin(url, inner)
            try:
                sheets.append(fetch(full, limit=MAX_SHEET_BYTES))
            except Exception:
                pass
    motd = got.get('setMotd') if isinstance(got.get('setMotd'), str) else ''
    return effects('\n'.join(sheets), motd, script)


# ---- the report ----

def report(found_new, first, checked, unreadable, broken):
    """The email: plain text, a section per new effect with its channel,
    what it is, and the code that does it."""
    lines = []
    count = sum(len(v) for v in found_new.values())
    if broken:
        lines += ['# CyTube APK: the channel effects watch couldn\'t read any channel', '',
                  'Every channel failed. CyTube may have changed how it sends a channel to a visitor,',
                  'or blocked GitHub. Paste this into Claude to have it looked at.', '']
    else:
        title = 'what channels do now that the app doesn\'t show' if first else 'new effects the app doesn\'t show yet'
        lines += [f'# CyTube APK: {title}', '',
                  f'{count} found, checking {len(checked)} channels: {", ".join(checked)}.',
                  'Paste this whole email into Claude to have them added: each one says which channel,',
                  'what the effect is, and the CSS (or script) that makes it.', '']
        # One section per channel and kind: what each is, and the code of
        # the first few.
        n = 0
        for channel in sorted(found_new, key=str.lower):
            by_kind = {}
            for key, (kind, what, code) in sorted(found_new[channel].items()):
                by_kind.setdefault(kind, []).append((what, code))
            for kind, items in by_kind.items():
                n += 1
                lines += [f'## {n}. {channel}: {TITLES.get(kind, kind)} ({len(items)})', '']
                lines += [f'- {what}' for what, _ in items[:MAX_LISTED]]
                if len(items) > MAX_LISTED:
                    lines.append(f'- and {len(items) - MAX_LISTED} more like these')
                lines += ['', 'Code' + (' (the first few)' if len(items) > MAX_CODE_SAMPLES else '') + ':', '```',
                          '\n\n'.join(code for _, code in items[:MAX_CODE_SAMPLES]), '```', '']
    if unreadable:
        lines += ['Couldn\'t read: ' + ', '.join(f'{c} ({why})' for c, why in sorted(unreadable.items())), '']
    text = '\n'.join(lines)
    return text if len(text) <= MAX_REPORT_CHARS else text[:MAX_REPORT_CHARS] + '\n\n(… cut: too long for one email)\n'


def watch(config_path, state_path, out_dir):
    with open(config_path, encoding='utf-8') as f:
        config = json.load(f)
    channels = []
    for c in config.get('watch', []):
        if NAME.fullmatch(c) and c.lower() not in {x.lower() for x in channels}:
            channels.append(c)

    try:
        with open(state_path, encoding='utf-8') as f:
            state = json.load(f)
    except (OSError, ValueError):
        state = None
    first = state is None
    seen = (state or {}).get('channels', {})

    found_new, unreadable, now = {}, {}, {}
    for i, channel in enumerate(channels):
        if i:
            time.sleep(PAUSE_SECONDS)
        try:
            found = read_channel(channel)
        except Exception as e:
            unreadable[channel] = str(e)[:120] or type(e).__name__
            # Not read: what was seen stays seen, so nothing is reported twice.
            if channel in seen:
                now[channel] = seen[channel]
            continue
        now[channel] = sorted(found)
        new = {k: v for k, v in found.items() if k not in set(seen.get(channel, []))}
        if new:
            found_new[channel] = new
        print(f'watch: {channel}: {len(found)} effects, {len(new)} new')

    broken = bool(channels) and len(unreadable) == len(channels)
    was_broken = bool((state or {}).get('broken'))
    os.makedirs(os.path.dirname(os.path.abspath(state_path)), exist_ok=True)
    with open(state_path, 'w', encoding='utf-8') as f:
        json.dump({'channels': now if not broken else seen, 'broken': broken}, f, indent=1)

    os.makedirs(out_dir, exist_ok=True)
    send = bool(found_new) or (broken and not was_broken)
    text = report(found_new, first, [c for c in channels if c not in unreadable], unreadable, broken) if send else ''
    with open(os.path.join(out_dir, 'report.txt'), 'w', encoding='utf-8', newline='\n') as f:
        f.write(text)
    summary = os.environ.get('GITHUB_STEP_SUMMARY')
    if summary:
        with open(summary, 'a', encoding='utf-8') as f:
            f.write(text or f'Nothing new on {len(channels) - len(unreadable)} channels.\n')
    print(f'watch: {"report written" if send else "nothing new"}')


# ---- YouTube in the app's own player ----

PLAYER_API = 'https://www.youtube.com/youtubei/v1/player?prettyPrint=false'
# Long-lived public videos: the first ever uploaded, and Blender's Big Buck Bunny.
YOUTUBE_VIDEOS = ('jNQXAC9IVRw', 'aqz-KE-bpKQ')
BROWSER = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36'


def player_body(client, video):
    """The app's request for [video] as [client] (YouTubeResolver.requestBody)."""
    context = dict(client.get('context') or {})
    context.update(clientName=client['name'], clientVersion=client['version'], userAgent=client['userAgent'],
                   hl='en', timeZone='UTC', utcOffsetMinutes=0)
    return json.dumps({
        'context': {'client': context},
        'videoId': video,
        'playbackContext': {'contentPlaybackContext': {'html5Preference': 'HTML5_PREF_WANTS'}},
        'contentCheckOk': True,
        'racyCheckOk': True,
    })


def youtube_opener():
    return urllib.request.build_opener(urllib.request.HTTPCookieProcessor(CookieJar()), PublicOnly)


def visitor(opener):
    """A returning visitor's ID, and its cookies kept in [opener], from a
    video page, as the app gets them (YouTubeSession)."""
    request = urllib.request.Request(f'https://www.youtube.com/watch?v={YOUTUBE_VIDEOS[0]}',
                                     headers={'User-Agent': BROWSER, 'Accept-Language': 'en'})
    with opener.open(request, timeout=30) as response:
        page = response.read(4_000_000).decode('utf-8', 'replace')
    m = re.search(r'"VISITOR_DATA":"([^"]+)"', page)
    return m.group(1) if m else None


def try_video(opener, client, video, visitor_id):
    """("ok" | "bot" | "broken", what happened) for [video] asked for as [client]."""
    headers = {
        'X-YouTube-Client-Name': str(client['id']), 'X-YouTube-Client-Version': client['version'],
        'Origin': 'https://www.youtube.com', 'User-Agent': client['userAgent'], 'Content-Type': 'application/json',
    }
    if visitor_id:
        headers['X-Goog-Visitor-Id'] = visitor_id
    request = urllib.request.Request(PLAYER_API, data=player_body(client, video).encode(), headers=headers)
    try:
        with opener.open(request, timeout=30) as response:
            answer = json.loads(response.read(8_000_000))
    except urllib.error.HTTPError as e:
        return 'broken', f'the player API answered HTTP {e.code}'
    status = answer.get('playabilityStatus') or {}
    if status.get('status') != 'OK':
        reason = ' '.join(str(status.get(k, '')) for k in ('status', 'reason')).strip()
        kind = 'bot' if status.get('status') == 'LOGIN_REQUIRED' and 'bot' in reason.lower() else 'broken'
        return kind, f'playabilityStatus {reason or "(none)"}'
    hls = (answer.get('streamingData') or {}).get('hlsManifestUrl')
    if not hls:
        return 'broken', 'OK, but no HLS stream (hlsManifestUrl) in the answer'
    agent = {'User-Agent': client['userAgent']}
    try:
        with opener.open(urllib.request.Request(hls, headers=agent), timeout=30) as response:
            master = response.read(2_000_000).decode('utf-8', 'replace')
        variants = [l for l in master.splitlines() if l.startswith('https://')]
        if '#EXT-X-STREAM-INF' not in master or not variants:
            return 'broken', 'the HLS stream lists no qualities'
        with opener.open(urllib.request.Request(variants[0], headers=agent), timeout=30) as response:
            playlist = response.read(2_000_000).decode('utf-8', 'replace')
        pieces = [l for l in playlist.splitlines() if l.startswith('https://')]
        if not pieces:
            return 'broken', 'the HLS quality lists no pieces'
        piece = urllib.request.Request(pieces[0], headers=dict(agent, Range='bytes=0-1023'))
        with opener.open(piece, timeout=30) as response:
            if response.status not in (200, 206):
                return 'broken', f'the first piece answered HTTP {response.status}'
    except urllib.error.HTTPError as e:
        return 'broken', f'the HLS stream answered HTTP {e.code} ({urllib.parse.urlsplit(e.url or hls).hostname})'
    return 'ok', 'a stream came back and its first piece downloaded'


def check_youtube(settings):
    """("ok" | "bot" | "broken" | "off", what happened, per video) for the
    app's YouTube settings (youtube-clients.json)."""
    if settings.get('enabled') is False:
        return 'off', ['youtube-clients.json has "enabled": false']
    clients = settings.get('clients') or []
    if not clients:
        return 'off', ['youtube-clients.json lists no clients']
    opener = youtube_opener()
    try:
        visitor_id = visitor(opener)
    except Exception as e:
        visitor_id = None
        print(f'watch: no visitor ID ({e!r})')
    seen, kinds = [], []
    for video in YOUTUBE_VIDEOS:
        outcome = None
        for client in clients:
            try:
                kind, what = try_video(opener, client, video, visitor_id)
            except Exception as e:
                kind, what = 'broken', f'{type(e).__name__}: {e}'[:200]
            seen.append(f'{video} as {client.get("name")}: {what}')
            if kind == 'ok':
                outcome = 'ok'
                break
            outcome = 'bot' if outcome in (None, 'bot') and kind == 'bot' else 'broken'
        kinds.append(outcome)
        if outcome == 'ok':
            return 'ok', seen
    return ('bot' if all(k == 'bot' for k in kinds) else 'broken'), seen


def youtube_report(event, seen, settings):
    """The email for [event] ("stopped", "off" or "back") in YouTube in the
    app's own player."""
    source = settings.get('from') or 'yt-dlp'
    names = ', '.join(str(c.get('name')) for c in settings.get('clients') or []) or 'none'
    if event == 'back':
        return '\n'.join(['# CyTube APK: YouTube in the app\'s own player works again', '',
                          f'Checked with {names} (from {source}): ' + (seen[-1] if seen else 'it plays.'), '']) + '\n'
    title = ('# CyTube APK: YouTube in the app\'s own player was switched off' if event == 'off'
             else '# CyTube APK: YouTube in the app\'s own player has stopped working')
    lines = [title, '',
             ('Checked' if event == 'off' else 'It failed two checks in a row')
             + f' with the clients in youtube-clients.json ({names}, from {source}).',
             'Meanwhile phones play YouTube videos in YouTube\'s own embedded player, by themselves.',
             'yt-dlp usually catches up within days, and the daily YouTube clients workflow brings',
             'the fix to phones. If it doesn\'t, paste this whole email into Claude.', '', 'What happened:']
    return '\n'.join(lines + [f'- {s}' for s in seen]) + '\n'


def next_youtube_state(state, status):
    """([state] after a check that found [status], what to email: "stopped",
    "off", "back" or None). A bot check says nothing either way. "Stopped"
    only after two checks in a row fail, so a one-off network blip isn't
    reported; switched off (by the YouTube clients workflow) at once."""
    state = dict(state or {})
    failed_runs, told = int(state.get('failed_runs', 0)), bool(state.get('told'))
    if status == 'bot':
        return state, None
    if status == 'ok':
        return {'failed_runs': 0, 'told': False}, ('back' if told else None)
    failed_runs += 1
    event = None
    if not told and (status == 'off' or failed_runs >= 2):
        event, told = ('off' if status == 'off' else 'stopped'), True
    return {'failed_runs': failed_runs, 'told': told}, event


def youtube(clients_path, state_path, out_dir):
    with open(clients_path, encoding='utf-8') as f:
        settings = json.load(f)
    try:
        with open(state_path, encoding='utf-8') as f:
            state = json.load(f)
    except (OSError, ValueError):
        state = {}
    status, seen = check_youtube(settings)
    state, event = next_youtube_state(state, status)
    os.makedirs(os.path.dirname(os.path.abspath(state_path)), exist_ok=True)
    with open(state_path, 'w', encoding='utf-8') as f:
        json.dump(state, f)
    text = youtube_report(event, seen, settings) if event else ''
    os.makedirs(out_dir, exist_ok=True)
    with open(os.path.join(out_dir, 'report.txt'), 'w', encoding='utf-8', newline='\n') as f:
        f.write(text)
    summary = os.environ.get('GITHUB_STEP_SUMMARY')
    if summary:
        with open(summary, 'a', encoding='utf-8') as f:
            f.write(f'YouTube in the app\'s own player: {status}\n\n' + '\n'.join(f'- {s}' for s in seen) + '\n')
    print(f'watch: YouTube {status}, {event or "nothing to email"}')


# ---- the email ----

def message(text, sender, to):
    """The email for [text]: plain text, its first line as its subject."""
    first = text.splitlines()[0].lstrip('# ').strip() if text.strip() else 'CyTube APK'
    mail = EmailMessage()
    mail['Subject'] = re.sub(r'[\r\n]+', ' ', first)[:150]
    mail['From'] = sender
    mail['To'] = to
    mail['Date'] = formatdate(usegmt=True)
    mail['Message-ID'] = make_msgid(domain=sender.rpartition('@')[2] if '@' in sender else None)
    mail.set_content(text)
    return mail


def gathered(report_dirs):
    """The reports with something in them, as one email's text, and a line
    for any check that itself failed (its job result in the environment)."""
    parts = []
    # Wherever under the folders a report is: however the artifacts landed.
    paths = sorted(os.path.join(root, name) for folder in report_dirs
                   for root, _, names in os.walk(folder) for name in names if name == 'report.txt')
    for path in paths:
        try:
            with open(path, encoding='utf-8') as f:
                text = f.read().strip()
        except OSError:
            continue
        if text:
            parts.append(text)
    failed = [name for name, var in (('channel effects', 'CHANNELS_RESULT'), ('YouTube', 'YOUTUBE_RESULT'))
              if os.environ.get(var) in ('failure', 'cancelled')]
    if failed:
        run = os.environ.get('RUN_URL', '')
        parts.append('# CyTube APK: the watch itself failed\n\n'
                     f'The {" and ".join(failed)} check crashed or ran out of time before it could report. Its log: {run}\n'
                     'Paste this into Claude with the log to have it fixed.')
    return '\n\n---\n\n'.join(parts)


def mail(report_dirs):
    text = gathered(report_dirs)
    if not text.strip():
        print('watch: nothing to send')
        return
    server = os.environ.get('MAIL_SERVER') or 'smtp.gmail.com'
    port = int(os.environ.get('MAIL_PORT') or 465)
    user, password, to = (os.environ.get(k, '') for k in ('MAIL_USERNAME', 'MAIL_PASSWORD', 'MAIL_TO'))
    if server == 'smtp.gmail.com':
        password = password.replace(' ', '')  # Google shows app passwords in groups of four
    if not (user and password and to):
        print('watch: no email account set up (MAIL_USERNAME, MAIL_PASSWORD, MAIL_TO); the report is in the run summary')
        return
    context = ssl.create_default_context()
    if port == 465:
        with smtplib.SMTP_SSL(server, port, context=context, timeout=60) as smtp:
            smtp.login(user, password)
            smtp.send_message(message(text, user, to))
    else:
        with smtplib.SMTP(server, port, timeout=60) as smtp:
            smtp.starttls(context=context)
            smtp.login(user, password)
            smtp.send_message(message(text, user, to))
    print('watch: emailed')


def main(argv):
    if len(argv) == 5 and argv[1] == 'channels':
        watch(argv[2], argv[3], argv[4])
    elif len(argv) == 5 and argv[1] == 'youtube':
        youtube(argv[2], argv[3], argv[4])
    elif len(argv) >= 3 and argv[1] == 'mail':
        mail(argv[2:])
    else:
        print('usage: watch.py channels CONFIG STATE REPORT_DIR | youtube CLIENTS STATE REPORT_DIR | mail REPORT_DIR...',
              file=sys.stderr)
        sys.exit(1)


if __name__ == '__main__':
    main(sys.argv)
