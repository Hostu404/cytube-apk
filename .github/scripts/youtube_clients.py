#!/usr/bin/env python3
"""Writes youtube-clients.json from the installed yt-dlp.

The app says it is one of these YouTube apps ("clients") when it asks YouTube
for a video's stream (see YouTubeClients and YouTubeResolver in the app). They
are the ones yt-dlp itself uses when it can't run YouTube's JavaScript, less any
that yt-dlp says need a token for HLS streams or a login, or that talk to
another host than www.youtube.com. With none left, the file says
"enabled": false and the app plays every YouTube video in YouTube's own player.
Only written when the clients change, and an "enabled": false set by hand is
kept.

Run by .github/workflows/youtube-clients.yml once a day. Exits non-zero, leaving
the file as it was, if yt-dlp's data isn't as expected (it's yt-dlp's inside
workings, which can change), so a bad run never reaches the app: GitHub emails
you about the failed run instead.

Usage: youtube_clients.py PATH
"""

import json
import re
import sys

NAME = re.compile(r'^[A-Z][A-Z0-9_]{1,39}$')
VERSION = re.compile(r'^[0-9A-Za-z][0-9A-Za-z._-]{0,31}$')
KEY = re.compile(r'^[A-Za-z][A-Za-z0-9]{0,39}$')
# Filled in by the app itself (or not wanted from yt-dlp's defaults).
SET_BY_APP = {'clientName', 'clientVersion', 'userAgent', 'hl', 'gl', 'visitorData'}
HOW = (
    "Who the app says it is when it asks YouTube for a video's stream, tried in order. "
    'Kept up to date from yt-dlp by .github/workflows/youtube-clients.yml; the app reads it at most '
    "twice a day. To play every YouTube video in YouTube's own player instead, set enabled to false: "
    'the workflow leaves it off until you set it back to true. (It turns it off itself, with no '
    'clients, when yt-dlp has none the app can use.)'
)


def plain(value, limit):
    """Printable ASCII, 1 to limit characters (as the app checks)."""
    return isinstance(value, str) and 1 <= len(value) <= limit and all(' ' <= c <= '~' for c in value)


def fail(message):
    print(f'youtube_clients: {message}', file=sys.stderr)
    sys.exit(1)


def client_entry(name, config, protocol):
    """The app's entry for yt-dlp's client `name`, or None if the app can't use it."""
    if config.get('REQUIRE_JS_PLAYER', True) or config.get('REQUIRE_AUTH', False):
        return None
    if config.get('INNERTUBE_HOST', 'www.youtube.com') != 'www.youtube.com':
        return None
    hls_policy = config.get('GVS_PO_TOKEN_POLICY', {}).get(protocol.HLS)
    player_policy = config.get('PLAYER_PO_TOKEN_POLICY')
    if getattr(hls_policy, 'required', False) or getattr(player_policy, 'required', False):
        return None
    client = config['INNERTUBE_CONTEXT']['client']
    entry = {
        'name': client['clientName'],
        'id': config['INNERTUBE_CONTEXT_CLIENT_NAME'],
        'version': client['clientVersion'],
        'userAgent': client['userAgent'],
        'context': {k: v for k, v in client.items() if k not in SET_BY_APP},
    }
    # The same checks the app makes: anything else and the app would ignore the whole file.
    if not NAME.match(entry['name']) or not VERSION.match(entry['version']):
        fail(f'{name}: unexpected name or version {entry["name"]!r} {entry["version"]!r}')
    if type(entry['id']) is not int or not 1 <= entry['id'] <= 999:
        fail(f'{name}: unexpected client number {entry["id"]!r}')
    if not plain(entry['userAgent'], 400):
        fail(f'{name}: unexpected user agent')
    if len(entry['context']) > 16:
        fail(f'{name}: too much context')
    for key, value in entry['context'].items():
        if not KEY.match(key) or not (type(value) is int or plain(value, 120)):
            fail(f'{name}: unexpected context {key}={value!r}')
    return entry


def main():
    if len(sys.argv) != 2:
        fail('usage: youtube_clients.py PATH')
    path = sys.argv[1]
    try:
        import yt_dlp.version
        from yt_dlp.extractor.youtube._base import INNERTUBE_CLIENTS, StreamingProtocol
        from yt_dlp.extractor.youtube._video import YoutubeIE
        names = tuple(YoutubeIE._DEFAULT_JSLESS_CLIENTS)
    except Exception as e:  # yt-dlp moved things: leave the file alone
        fail(f"can't read yt-dlp's clients: {e!r}")

    clients = []
    for name in names:
        config = INNERTUBE_CLIENTS.get(name)
        if config is None:
            fail(f'yt-dlp has no client {name!r}')
        try:
            entry = client_entry(name, config, StreamingProtocol)
        except (KeyError, TypeError, AttributeError) as e:
            fail(f"{name}: can't read it: {e!r}")
        if entry is not None:
            clients.append(entry)
    if len(clients) > 5:
        clients = clients[:5]

    existing = None
    try:
        with open(path, encoding='utf-8') as f:
            existing = json.load(f)
    except FileNotFoundError:
        pass
    except ValueError:
        print('youtube_clients: the file there was broken; writing it afresh')
    if not isinstance(existing, dict):
        existing = None

    # "enabled": false with clients in the file is someone's doing (this script
    # only ever turns it off with none), so it stays off until they turn it on.
    off_by_hand = existing is not None and existing.get('enabled') is False and bool(existing.get('clients'))
    enabled = bool(clients) and not off_by_hand
    if existing is not None and existing.get('enabled') == enabled and existing.get('clients') == clients:
        print(f'youtube_clients: no change ({[c["name"] for c in clients]}, enabled={enabled})')
        return

    document = {
        '_how': HOW,
        'enabled': enabled,
        'from': f'yt-dlp {yt_dlp.version.__version__}',
        'clients': clients,
    }
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(document, f, indent=2, ensure_ascii=True)
        f.write('\n')
    print(f'youtube_clients: wrote {[c["name"] for c in clients]}, enabled={enabled}, '
          f'from yt-dlp {yt_dlp.version.__version__}')


if __name__ == '__main__':
    main()
