"""Tests for youtube_clients.py's merge step: what may reach
youtube-clients.json from the job that runs yt-dlp. Standard library only:

    python3 -I -B -m unittest discover -s .github/scripts -p 'test_*.py'
"""

import copy
import io
import json
import os
import tempfile
import unittest
from contextlib import redirect_stderr, redirect_stdout

import youtube_clients

GOOD_CLIENT = {
    'name': 'VISIONOS',
    'id': 101,
    'version': '1.02',
    'userAgent': 'Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) AppleWebKit/605.1.15 '
                 '(KHTML, like Gecko) Version/26.0 Safari/605.1.15',
    'context': {'deviceMake': 'Apple', 'deviceModel': 'RealityDevice17,1', 'osName': 'visionOS',
                'osVersion': '26.5.23O471', 'androidSdkVersion': 30},
}
GOOD = {'from': 'yt-dlp 2026.12.12', 'clients': [GOOD_CLIENT]}


class MergeTest(unittest.TestCase):

    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.found = os.path.join(self.dir.name, 'found.json')
        self.path = os.path.join(self.dir.name, 'youtube-clients.json')

    def tearDown(self):
        self.dir.cleanup()

    def merge(self, found, existing=None):
        """Runs merge on [found] (written as given: text, or JSON of an
        object); the exit code (0 for none) and what PATH holds after."""
        with open(self.found, 'w', encoding='utf-8') as f:
            f.write(found if isinstance(found, str) else json.dumps(found))
        if existing is not None:
            with open(self.path, 'w', encoding='utf-8') as f:
                json.dump(existing, f)
        code = 0
        with redirect_stdout(io.StringIO()), redirect_stderr(io.StringIO()):
            try:
                youtube_clients.merge(self.found, self.path)
            except SystemExit as e:
                code = e.code
        try:
            with open(self.path, encoding='utf-8') as f:
                written = json.load(f)
        except FileNotFoundError:
            written = None
        return code, written

    def refused(self, found, why):
        before = {'enabled': True, 'clients': [GOOD_CLIENT], 'from': 'yt-dlp 2026.1.1'}
        code, written = self.merge(found, existing=before)
        self.assertEqual(1, code, why)
        self.assertEqual(before, written, f'{why}: the file was changed')

    def with_client(self, **changes):
        found = copy.deepcopy(GOOD)
        found['clients'][0].update(changes)
        return found

    def test_good_clients_are_written_as_the_app_reads_them(self):
        code, written = self.merge(GOOD)
        self.assertEqual(0, code)
        self.assertEqual(True, written['enabled'])
        self.assertEqual('yt-dlp 2026.12.12', written['from'])
        self.assertEqual([GOOD_CLIENT], written['clients'])
        self.assertEqual(youtube_clients.HOW, written['_how'])

    def test_the_same_clients_again_change_nothing(self):
        _, first = self.merge(GOOD)
        again = copy.deepcopy(GOOD)
        again['from'] = 'yt-dlp 2027.1.1'   # a newer yt-dlp with the same clients
        _, second = self.merge(again)
        self.assertEqual(first, second)

    def test_no_usable_client_turns_it_off(self):
        code, written = self.merge({'from': 'yt-dlp 2026.12.12', 'clients': []},
                                   existing={'enabled': True, 'clients': [GOOD_CLIENT]})
        self.assertEqual(0, code)
        self.assertEqual(False, written['enabled'])
        self.assertEqual([], written['clients'])

    def test_off_by_hand_stays_off(self):
        newer = self.with_client(version='1.03')
        code, written = self.merge(newer, existing={'enabled': False, 'clients': [GOOD_CLIENT]})
        self.assertEqual(0, code)
        self.assertEqual(False, written['enabled'])
        self.assertEqual('1.03', written['clients'][0]['version'])

    def test_what_the_app_would_refuse_never_reaches_the_file(self):
        cases = {
            'not JSON': 'not json',
            'a list, not an object': [],
            'an extra top-level key': dict(GOOD, enabled=True),
            'no "from"': {'clients': [GOOD_CLIENT]},
            'a "from" that is not yt-dlp': dict(GOOD, **{'from': 'evil 1.0'}),
            'a "from" with a newline': dict(GOOD, **{'from': 'yt-dlp 1.0\n'}),
            'too many clients': dict(GOOD, clients=[GOOD_CLIENT] * 6),
            'an extra client key': self.with_client(url='https://evil.example/'),
            'a missing client key': {'from': GOOD['from'], 'clients': [
                {k: v for k, v in GOOD_CLIENT.items() if k != 'context'}]},
            'a lowercase name': self.with_client(name='visionos'),
            'a name with a trailing newline': self.with_client(name='VISIONOS\n'),
            'a number that is true': self.with_client(id=True),
            'a number that is a float': self.with_client(id=101.0),
            'a number out of range': self.with_client(id=1000),
            'a version with a space': self.with_client(version='1 02'),
            'a user agent with a newline (a header smuggled in)': self.with_client(
                userAgent='Mozilla/5.0\r\nX-Evil: 1'),
            'a user agent that is not ASCII': self.with_client(userAgent='Mozilla/5.0 \u00e9'),
            'a user agent too long': self.with_client(userAgent='a' * 401),
            'a context key the app sets itself': self.with_client(
                context={'visitorData': 'x'}),
            'a context key with a dash': self.with_client(context={'device-make': 'x'}),
            'a context value that is an object': self.with_client(context={'deviceMake': {'a': 1}}),
            'a context value that is a bool': self.with_client(context={'deviceMake': True}),
            'a context number too big for the app': self.with_client(context={'n': 2 ** 31}),
            'a context text too long': self.with_client(context={'deviceMake': 'a' * 121}),
            'too much context': self.with_client(context={f'k{i}': 'v' for i in range(17)}),
        }
        for why, found in cases.items():
            with self.subTest(why):
                self.refused(found, why)

    def test_an_oversized_file_is_refused_without_reading_it_all(self):
        self.refused(' ' * (youtube_clients.MAX_FOUND_BYTES + 1) + json.dumps(GOOD), 'oversized')

    def test_not_utf8_is_refused(self):
        with open(self.found, 'wb') as f:
            f.write(b'\xff\xfe{}')
        with redirect_stdout(io.StringIO()), redirect_stderr(io.StringIO()):
            with self.assertRaises(SystemExit) as raised:
                youtube_clients.merge(self.found, self.path)
        self.assertEqual(1, raised.exception.code)
        self.assertFalse(os.path.exists(self.path))


if __name__ == '__main__':
    unittest.main()
