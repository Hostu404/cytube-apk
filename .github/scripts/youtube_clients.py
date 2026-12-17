#!/usr/bin/env python3
"""Writes youtube-clients.json from the installed yt-dlp, in two steps.

The app says it is one of these YouTube apps ("clients") when it asks YouTube
for a video's stream (see YouTubeClients and YouTubeResolver in the app). They
are the ones yt-dlp itself uses when it can't run YouTube's JavaScript, less any
that yt-dlp says need a token for HLS streams or a login, or that talk to
another host than www.youtube.com. With none left, the file says
"enabled": false and the app plays every YouTube video in YouTube's own player.
Only written when the clients change, and an "enabled": false set by hand is
kept.

Run by .github/workflows/youtube-clients.yml once a day, as two steps in two
jobs, because yt-dlp is downloaded fresh from PyPI and run every day and must
never run where a token can push to the repository:

  youtube_clients.py read FOUND
      Imports the installed yt-dlp and writes what it has to FOUND: the clients
      the app can use, and which yt-dlp they come from. Runs in a job with a
      read-only token. Exits non-zero if yt-dlp's data isn't as expected (it's
      yt-dlp's inside workings, which can change), so a bad run never reaches
      the app: GitHub emails you about the failed run instead.

  youtube_clients.py merge FOUND PATH
      Python's standard library only, nothing downloaded: checks FOUND against
      the rules the app checks the file with (YouTubeClients.parse in the app),
      and writes PATH from it when the clients changed. Runs in the job that
      commits. Whatever FOUND holds, all that can reach PATH is client details
      that pass those rules; anything else and it exits non-zero, writing
      nothing.
"""

import json
import os
import re
import sys
import tempfile

# The same checks the app makes: anything else and the app would ignore the
# whole file. Whole strings only (fullmatch: a trailing newline doesn't pass).
NAME = re.compile(r'[A-Z][A-Z0-9_]{1,39}')
VERSION = re.compile(r'[0-9A-Za-z][0-9A-Za-z._-]{0,31}')
KEY = re.compile(r'[A-Za-z][A-Za-z0-9]{0,39}')
FROM = re.compile(r'yt-dlp [0-9A-Za-z.+_-]{1,40}')
MAX_CLIENTS = 5
MAX_CONTEXT = 16
MAX_USER_AGENT = 400
MAX_CONTEXT_TEXT = 120
# What a context number may be: the app reads them as a 32-bit Int.
INT_MIN, INT_MAX = -2 ** 31, 2 ** 31 - 1
# As the app takes the file: at most 64 KB.
MAX_FOUND_BYTES = 64 * 1024
CLIENT_KEYS = {'name', 'id', 'version', 'userAgent', 'context'}
# Filled in by the app itself (or not wanted from yt-dlp's defaults).
SET_BY_APP = {'clientName', 'clientVersion', 'userAgent', 'hl', 'gl', 'visitorData'}
HOW = (
    "Who the app says it is when it asks YouTube for a video's stream, tried in order. "
    'Kept up to date from yt-dlp by .github/workflows/youtube-clients.yml; the app reads it at most '
    "twice a day. To play every YouTube video in YouTube's own player instead, set enabled to false: "
    'the workflow leaves it off until you set it back to true. (It turns it off itself, with no '
    'clients, when yt-dlp has none the app can use.)'
)


class Refused(Exception):
    """FOUND (or yt-dlp's data) isn't what it should be."""


def fail(message):
    print(f'youtube_clients: {message}', file=sys.stderr)
    sys.exit(1)


def plain(value, limit):
    """Printable ASCII, 1 to limit characters (as the app checks)."""
    return isinstance(value, str) and 1 <= len(value) <= limit and all(' ' <= c <= '~' for c in value)


def checked_client(entry):
    """[entry] as the app takes a client, or Refused: exactly the five keys,
    each of the kind and shape the app accepts. A new dict, so nothing else
    that came with it is carried on."""
    if not isinstance(entry, dict) or set(entry) != CLIENT_KEYS:
        raise Refused(f'a client needs exactly {sorted(CLIENT_KEYS)}')
    name, number, version = entry['name'], entry['id'], entry['version']
    user_agent, context = entry['userAgent'], entry['context']
    if not isinstance(name, str) or not NAME.fullmatch(name):
        raise Refused(f'unexpected client name {name!r}')
    # type() rather than isinstance(): a JSON true is a bool, which is an int to Python.
    if type(number) is not int or not 1 <= number <= 999:
        raise Refused(f'{name}: unexpected client number {number!r}')
    if not isinstance(version, str) or not VERSION.fullmatch(version):
        raise Refused(f'{name}: unexpected version {version!r}')
    if not plain(user_agent, MAX_USER_AGENT):
        raise Refused(f'{name}: unexpected user agent')
    if not isinstance(context, dict) or len(context) > MAX_CONTEXT:
        raise Refused(f'{name}: unexpected context')
    clean = {}
    for key, value in context.items():
        if not isinstance(key, str) or not KEY.fullmatch(key) or key in SET_BY_APP:
            raise Refused(f'{name}: unexpected context key {key!r}')
        if type(value) is int:
            if not INT_MIN <= value <= INT_MAX:
                raise Refused(f'{name}: context {key} out of range')
        elif not plain(value, MAX_CONTEXT_TEXT):
            raise Refused(f'{name}: unexpected context {key}={value!r}')
        clean[key] = value
    return {'name': name, 'id': number, 'version': version, 'userAgent': user_agent, 'context': clean}


def checked_found(text):
    """FOUND's text as (from, clients), or Refused."""
    try:
        found = json.loads(text)
    except ValueError as e:
        raise Refused(f'not JSON: {e}')
    if not isinstance(found, dict) or set(found) != {'from', 'clients'}:
        raise Refused('expected exactly "from" and "clients"')
    source, clients = found['from'], found['clients']
    if not isinstance(source, str) or not FROM.fullmatch(source):
        raise Refused(f'unexpected "from" {source!r}')
    if not isinstance(clients, list) or len(clients) > MAX_CLIENTS:
        raise Refused(f'expected a list of at most {MAX_CLIENTS} clients')
    return source, [checked_client(c) for c in clients]


# ---- read: yt-dlp's clients ----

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
    # Checked here too, so a change in yt-dlp fails this job rather than the next.
    return checked_client(entry)


def read(out_path):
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
        except Refused as e:
            fail(f'{name}: {e}')
        if entry is not None:
            clients.append(entry)
    found = {'from': f'yt-dlp {yt_dlp.version.__version__}', 'clients': clients[:MAX_CLIENTS]}
    try:
        checked_found(json.dumps(found))
    except Refused as e:
        fail(str(e))
    with open(out_path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(found, f, indent=2, ensure_ascii=True)
        f.write('\n')
    print(f'youtube_clients: found {[c["name"] for c in found["clients"]]} in {found["from"]}')


# ---- merge: the file the app reads ----

def merge(found_path, path):
    with open(found_path, 'rb') as f:
        data = f.read(MAX_FOUND_BYTES + 1)
    if len(data) > MAX_FOUND_BYTES:
        fail(f'what read found is over {MAX_FOUND_BYTES} bytes')
    try:
        source, clients = checked_found(data.decode('utf-8'))
    except UnicodeDecodeError:
        fail('what read found is not UTF-8')
    except Refused as e:
        fail(f'what read found was refused: {e}')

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

    document = {'_how': HOW, 'enabled': enabled, 'from': source, 'clients': clients}
    # Written whole or not at all.
    folder = os.path.dirname(os.path.abspath(path))
    fd, temp = tempfile.mkstemp(dir=folder, prefix='.youtube-clients-', suffix='.json')
    try:
        with os.fdopen(fd, 'w', encoding='utf-8', newline='\n') as f:
            json.dump(document, f, indent=2, ensure_ascii=True)
            f.write('\n')
        os.replace(temp, path)
    except BaseException:
        if os.path.exists(temp):
            os.unlink(temp)
        raise
    print(f'youtube_clients: wrote {[c["name"] for c in clients]}, enabled={enabled}, from {source}')


def main(argv):
    if len(argv) == 3 and argv[1] == 'read':
        read(argv[2])
    elif len(argv) == 4 and argv[1] == 'merge':
        merge(argv[2], argv[3])
    else:
        fail('usage: youtube_clients.py read FOUND | merge FOUND PATH')


if __name__ == '__main__':
    main(sys.argv)
