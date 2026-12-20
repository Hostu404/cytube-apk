"""Tests for watch.py: what counts as a notable channel effect, reporting
each once, the YouTube check's alarms, and the email. Run with
python3 -m unittest discover -s .github/scripts -p 'test_*.py'."""

import json
import os
import tempfile
import unittest
from unittest import mock

import watch


def kinds(found):
    return sorted(found)


class Effects(unittest.TestCase):
    def test_moving_text_is_drawn_by_the_app_so_never_reported(self):
        css = """
            .shake { display: inline-block; animation: shaky .5s infinite }
            @keyframes shaky { 0% { transform: translate(1px, 1px) } 100% { transform: translate(-1px, -1px) } }
            .flip { display: inline-block; transform: scaleX(-1) }
            .marq_f { animation: m 4s linear infinite } @keyframes m { 0% { left: -25% } 100% { left: 115% } }
            .rainbow { animation: hue 2s infinite }
            @keyframes hue { 0% { color: red } 100% { color: blue } }
        """
        self.assertEqual([], kinds(watch.effects(css, '', '')))

    def test_false_alarms_from_the_first_email(self):
        css = '''
            .drugs { animation: hue .7s linear 300 } @keyframes hue { to { filter: hue-rotate(360deg) } }
            .barrel_roll { transition: transform 3s ease; transform: rotate(360deg) }
            #chatwrap, #motdrow { filter: grayscale(1) contrast(1.05) }
        '''
        self.assertEqual([], kinds(watch.effects(css, '', '')))
        self.assertEqual(['blur', 'invert'], watch.strong_filters('blur(4px) invert(100%) brightness(1.1)'))

    def test_one_rule_is_shown_once(self):
        code = '.a, .b, .c { position: fixed }'
        found = {'sneedtv': {f'floater:.{c}': ('floater', f'.{c} floats', code) for c in 'abc'}}
        self.assertEqual(1, watch.report(found, True, ['sneedtv'], {}, False).count(code))

    def test_animated_page_part(self):
        css = '#chatwrap { animation: wobble 1s infinite } @keyframes wobble { 50% { transform: rotate(2deg) } }'
        self.assertEqual(['page_animation:#chatwrap'], kinds(watch.effects(css, '', '')))

    def test_page_filters_the_app_does_not_mirror(self):
        self.assertEqual(['page_filter:body:invert'], kinds(watch.effects('body { filter: invert(1) }', '', '')))
        # Grayscale is mirrored by the app: nothing to report.
        self.assertEqual([], kinds(watch.effects('body { filter: grayscale(1) }', '', '')))

    def test_decoration_over_the_page(self):
        css = '#videowrap::before { content: ""; position: absolute; background: url(https://x.test/garland.png) }'
        self.assertEqual(['overlay:#videowrap::before'], kinds(watch.effects(css, '', '')))

    def test_floating_things_the_apps_snow_draws_are_not_reported(self):
        css = '.snowflake { position: fixed; animation: fall 10s linear infinite } @keyframes fall { to { top: 100% } }'
        self.assertEqual([], kinds(watch.effects(css, '<div class="snowflake">❅</div>', '')))

    def test_floating_pictures_and_script_made_pieces_are(self):
        css = '.leaf { position: fixed; animation: fall 10s linear infinite } @keyframes fall { to { top: 100% } }'
        found = watch.effects(css, '<div class="leaf"><img src="https://x.test/leaf.png"></div>', '')
        self.assertEqual(['floater:.leaf'], kinds(found))
        self.assertIn('pictures', found['floater:.leaf'][1])
        self.assertIn('script', watch.effects(css, '<p>Welcome</p>', '')['floater:.leaf'][1])
        self.assertIn("the channel's script makes", watch.effects(css, '<p>Hi</p>', 'el.className = "leaf";')['floater:.leaf'][1])
        self.assertIn('the notice was empty', watch.effects(css, '', '')['floater:.leaf'][1])

    def test_effect_libraries_in_the_script(self):
        found = watch.effects('', '', 'var s = new SnowStorm(); snowStorm.start();')
        self.assertEqual(['script_effect:snowstorm'], kinds(found))

    def test_small_changes_are_never_reported(self):
        css = """
            @import url("https://fonts.googleapis.com/css?family=Comic");
            @font-face { font-family: Fancy; src: url(https://x.test/f.woff2) }
            .username { font-family: Fancy; color: #ff0 }
            .chat-msg-Bob { border: 1px solid red; border-radius: 6px; background: #222 }
            #messagebuffer { background: #111; color: #eee }
            @media (max-width: 600px) { #chatwrap { width: 100% } }
            .redtext { color: red; font-weight: bold }
        """
        self.assertEqual([], kinds(watch.effects(css, '', 'console.log(1)')))

    def test_child_selectors_and_whole_class_names(self):
        found = watch.effects('body > #chatwrap {animation: s 1s infinite} @keyframes s {50% {transform: rotate(5deg)}}', '', '')
        self.assertIn('page_animation:body>#chatwrap', found)
        css = '.snow {position: fixed; animation: f 9s linear infinite} @keyframes f {to {top: 100%}}'
        self.assertIn('floater:.snow', watch.effects(css, '<div class="snow-flake">❄</div>', ''))

    def test_effects_inside_media_rules_still_count(self):
        css = '@media (min-width: 1px) { #chatwrap { animation: s 1s infinite } } @keyframes s { to { transform: rotate(360deg) } }'
        self.assertEqual(['page_animation:#chatwrap'], kinds(watch.effects(css, '', '')))


class Reading(unittest.TestCase):
    def test_polling_packets(self):
        self.assertEqual(['40{"sid":"x"}', '42["setMotd","hi"]'], watch.packets('40{"sid":"x"}\x1e42["setMotd","hi"]'))

    def test_linked_sheets(self):
        css = '@import url("https://a.test/one.css"); @import "//b.test/two.css"; @import url(http://c.test/three.css);'
        script = 'link.href = "https://d.test/four.css";'
        self.assertEqual(
            ['https://x.test/external.css', 'https://a.test/one.css', 'https://b.test/two.css', 'https://d.test/four.css'],
            watch.linked_sheets(css, script, {'externalcss': 'https://x.test/external.css'}))

    def test_joining_ends_when_the_channel_goes_quiet(self):
        answers = iter([
            '{"servers": [{"url": "https://zip.test:8443", "secure": true}]}',
            '0{"sid": "abc", "pingInterval": 25000}', 'ok', '40{"sid": "x"}', 'ok',
            '42["channelOpts", {"externalcss": ""}]\x1e42["channelCSSJS", {"css": ".a {}", "js": ""}]',
            TimeoutError('timed out'), 'ok'])
        sent = []

        def fake(url, data=None, limit=None, timeout=None):
            sent.append(data)
            answer = next(answers)
            if isinstance(answer, Exception):
                raise answer
            return answer
        with mock.patch.object(watch, 'fetch', side_effect=fake):
            got = watch.join('sneedtv')
        self.assertEqual('.a {}', got['channelCSSJS']['css'])
        self.assertEqual('42["joinChannel", {"name": "sneedtv"}]', sent[4])
        self.assertEqual('41\x1e1', sent[-1])

    def test_the_external_script_is_read_as_text(self):
        joined = {'channelCSSJS': {'css': '', 'js': ''}, 'channelOpts': {'externaljs': 'https://x.test/channel.js'}}
        with mock.patch.object(watch, 'join', return_value=joined), \
                mock.patch.object(watch, 'fetch', return_value='window.snowStorm = new SnowStorm();') as fetch:
            found = watch.read_channel('afterparty')
        self.assertIn('script_effect:snowstorm', found)
        self.assertEqual('https://x.test/channel.js', fetch.call_args_list[0].args[0])

    def test_only_public_https_addresses_are_fetched(self):
        self.assertFalse(watch.public_address('http://example.com/a.css'))
        self.assertFalse(watch.public_address('https://127.0.0.1/a.css'))
        self.assertFalse(watch.public_address('https://10.0.0.5/a.css'))
        self.assertFalse(watch.public_address('https://169.254.169.254/latest'))


class Channels(unittest.TestCase):
    def run_watch(self, results, folder):
        config = os.path.join(folder, 'watch.json')
        with open(config, 'w') as f:
            json.dump({'watch': ['sneedtv', 'v4c', 'SneedTV']}, f)

        def read(channel):
            outcome = results[channel]
            if isinstance(outcome, Exception):
                raise outcome
            return outcome

        report_dir = os.path.join(folder, 'report')
        with mock.patch.object(watch, 'read_channel', side_effect=read), \
                mock.patch.object(watch, 'fetch', side_effect=watch.Unreadable('offline')), \
                mock.patch.object(watch, 'PAUSE_SECONDS', 0), \
                mock.patch.dict(os.environ, {}, clear=False):
            os.environ.pop('GITHUB_STEP_SUMMARY', None)
            watch.watch(config, os.path.join(folder, 'state', 'state.json'), report_dir)
        with open(os.path.join(report_dir, 'report.txt')) as f:
            return f.read()

    def test_each_effect_is_reported_once(self):
        shake = {'page_animation:#chatwrap': ('page_animation', '#chatwrap is animated', '#chatwrap{}')}
        spin = {'page_animation:#motd': ('page_animation', '#motd is animated', '#motd{}')}
        with tempfile.TemporaryDirectory() as folder:
            first = self.run_watch({'sneedtv': shake, 'v4c': {}}, folder)
            self.assertIn('what channels do now', first)
            self.assertIn('sneedtv: an animated part of the page', first)
            self.assertIn('checking 2 channels: sneedtv, v4c.', first)
            self.assertEqual('', self.run_watch({'sneedtv': shake, 'v4c': {}}, folder))
            self.assertIn('sneedtv: an animated part of the page (1)', first)
            third = self.run_watch({'sneedtv': {**shake, **spin}, 'v4c': {}}, folder)
            self.assertIn('#motd', third)
            self.assertNotIn('#chatwrap is animated', third)

    def test_a_channel_that_cant_be_read_doesnt_report_its_effects_again(self):
        shake = {'page_animation:#chatwrap': ('page_animation', '#chatwrap is animated', '#chatwrap{}')}
        with tempfile.TemporaryDirectory() as folder:
            self.run_watch({'sneedtv': shake, 'v4c': {}}, folder)
            self.run_watch({'sneedtv': watch.Unreadable('timeout'), 'v4c': {}}, folder)
            self.assertEqual('', self.run_watch({'sneedtv': shake, 'v4c': {}}, folder))

    def test_every_channel_failing_is_emailed_once(self):
        down = {'sneedtv': watch.Unreadable('refused'), 'v4c': watch.Unreadable('refused')}
        with tempfile.TemporaryDirectory() as folder:
            self.run_watch({'sneedtv': {}, 'v4c': {}}, folder)
            self.assertIn("couldn't read any channel", self.run_watch(down, folder))
            self.assertEqual('', self.run_watch(down, folder))


class YouTube(unittest.TestCase):
    def test_stopped_only_after_two_failed_checks_then_back_once(self):
        state, event = watch.next_youtube_state({}, 'ok')
        self.assertIsNone(event)
        state, event = watch.next_youtube_state(state, 'broken')
        self.assertIsNone(event)                          # one failure: maybe a blip
        state, event = watch.next_youtube_state(state, 'broken')
        self.assertEqual('stopped', event)
        state, event = watch.next_youtube_state(state, 'broken')
        self.assertIsNone(event)                          # told already
        state, event = watch.next_youtube_state(state, 'bot')
        self.assertIsNone(event)                          # a bot check says nothing
        state, event = watch.next_youtube_state(state, 'ok')
        self.assertEqual('back', event)
        self.assertEqual((state, None), watch.next_youtube_state(state, 'ok'))

    def test_switched_off_is_told_at_once(self):
        self.assertEqual('off', watch.next_youtube_state({}, 'off')[1])

    def test_switched_off_needs_no_request(self):
        self.assertEqual('off', watch.check_youtube({'enabled': False, 'clients': []})[0])

    def test_the_request_is_the_apps(self):
        client = {'name': 'VISIONOS', 'id': 101, 'version': '1.02', 'userAgent': 'UA',
                  'context': {'deviceMake': 'Apple', 'osName': 'visionOS'}}
        body = json.loads(watch.player_body(client, 'abc'))
        self.assertEqual('abc', body['videoId'])
        self.assertEqual({'deviceMake': 'Apple', 'osName': 'visionOS', 'clientName': 'VISIONOS', 'clientVersion': '1.02',
                          'userAgent': 'UA', 'hl': 'en', 'timeZone': 'UTC', 'utcOffsetMinutes': 0},
                         body['context']['client'])
        self.assertTrue(body['contentCheckOk'] and body['racyCheckOk'])

    def test_the_email_says_what_happened(self):
        settings = {'from': 'yt-dlp 2026.12.12', 'clients': [{'name': 'VISIONOS'}]}
        text = watch.youtube_report('stopped', ['abc as VISIONOS: the first piece answered HTTP 403'], settings)
        self.assertTrue(text.startswith("# CyTube APK: YouTube in the app's own player has stopped working"))
        self.assertIn('It failed two checks in a row with the clients in youtube-clients.json (VISIONOS, from yt-dlp 2026.12.12).', text)
        self.assertIn('- abc as VISIONOS: the first piece answered HTTP 403', text)


class Mail(unittest.TestCase):
    def test_reports_go_in_one_email(self):
        with tempfile.TemporaryDirectory() as folder:
            for name, text in (('report-channels', '# A\nchannels'), ('report-youtube', '# B\nyoutube'), ('report-x', '')):
                os.makedirs(os.path.join(folder, name))
                with open(os.path.join(folder, name, 'report.txt'), 'w') as f:
                    f.write(text)
            with mock.patch.dict(os.environ, {'CHANNELS_RESULT': 'success', 'YOUTUBE_RESULT': 'success'}):
                text = watch.gathered([folder])
        self.assertEqual('# A\nchannels\n\n---\n\n# B\nyoutube', text)

    def test_a_crashed_check_is_emailed(self):
        with tempfile.TemporaryDirectory() as folder, \
                mock.patch.dict(os.environ, {'CHANNELS_RESULT': 'failure', 'YOUTUBE_RESULT': 'skipped', 'RUN_URL': 'https://x/run'}):
            text = watch.gathered([folder])
        self.assertIn('the watch itself failed', text)
        self.assertIn('channel effects check crashed', text)
        self.assertIn('https://x/run', text)
        with tempfile.TemporaryDirectory() as folder, \
                mock.patch.dict(os.environ, {'CHANNELS_RESULT': 'skipped', 'YOUTUBE_RESULT': 'cancelled'}):
            self.assertIn('YouTube check crashed or ran out of time', watch.gathered([folder]))

    def test_the_subject_is_the_first_line(self):
        message = watch.message('# CyTube APK: new effects\r\nInjected: header\n\nbody', 'from@x.test', 'to@x.test')
        self.assertEqual('CyTube APK: new effects', message['Subject'])
        self.assertEqual('to@x.test', message['To'])
        self.assertTrue(message['Date'] and message['Message-ID'].endswith('@x.test>'))

    def test_nothing_is_sent_without_a_report(self):
        with tempfile.TemporaryDirectory() as folder, mock.patch.object(watch.smtplib, 'SMTP_SSL') as smtp, \
                mock.patch.dict(os.environ, {'CHANNELS_RESULT': 'success', 'YOUTUBE_RESULT': 'success'}):
            watch.mail([folder])
        smtp.assert_not_called()


if __name__ == '__main__':
    unittest.main()
