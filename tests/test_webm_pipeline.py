"""Exercise the bundled yt-dlp WebM paths with synthetic streams on loopback."""
from functools import partial
import http.server
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import threading
import unittest

ROOT = Path(__file__).resolve().parents[1]
ENGINE = ROOT / 'app/src/main/res/raw/ytdlp'
FFMPEG = shutil.which('ffmpeg')
FFPROBE = shutil.which('ffprobe')


class MediaHandler(http.server.SimpleHTTPRequestHandler):
    def log_message(self, *args):
        pass


@unittest.skipUnless(FFMPEG and FFPROBE, 'requires ffmpeg and ffprobe')
class WebmPipelineTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cache = ROOT / '.cache'
        cache.mkdir(exist_ok=True)
        temporary = tempfile.TemporaryDirectory(dir=cache)
        cls.addClassCleanup(temporary.cleanup)
        cls.folder = Path(temporary.name)
        cls.encode('testsrc2=size=64x64:rate=5', 'video-vp9.webm', '-c:v', 'libvpx-vp9')
        cls.encode('sine=frequency=600:sample_rate=48000', 'audio-opus.webm', '-c:a', 'libopus')
        cls.encode('testsrc2=size=64x64:rate=5', 'video-avc.mp4', '-c:v', 'libx264')
        cls.encode('sine=frequency=600:sample_rate=48000', 'audio-aac.m4a', '-c:a', 'aac')

        server = http.server.ThreadingHTTPServer(
            ('127.0.0.1', 0), partial(MediaHandler, directory=cls.folder))
        cls.addClassCleanup(server.server_close)
        threading.Thread(target=server.serve_forever, daemon=True).start()
        cls.addClassCleanup(server.shutdown)
        cls.origin = f'http://127.0.0.1:{server.server_port}'

    @classmethod
    def encode(cls, source, name, *codec_args):
        subprocess.run([FFMPEG, '-hide_banner', '-loglevel', 'error', '-nostdin',
                        '-f', 'lavfi', '-i', source, '-t', '0.6', *codec_args, str(cls.folder/name)],
                       check=True, capture_output=True, timeout=30)

    def download(self, case, video, audio):
        options = []
        for kind, (filename, codec) in [('video', video), ('audio', audio)]:
            options.append({
                'format_id': kind,
                'url': f'{self.origin}/{filename}',
                'ext': filename.rsplit('.', 1)[1],
                'vcodec': codec if kind == 'video' else 'none',
                'acodec': codec if kind == 'audio' else 'none',
            })
        metadata = self.folder / f'{case}.info.json'
        metadata.write_text(json.dumps({'id': case, 'title': case, 'formats': options}), encoding='utf-8')
        result = subprocess.run(
            [sys.executable, str(ENGINE), '--ignore-config', '--no-playlist', '--no-warnings',
             '--no-simulate', '--socket-timeout', '3', '--retries', '0', '--ffmpeg-location',
             str(Path(FFMPEG).parent), '--load-info-json', str(metadata), '-f', 'video+audio',
             '--merge-output-format', 'webm/mkv', '--recode-video', 'webm',
             '-o', str(self.folder/f'{case}.%(ext)s')],
            capture_output=True, text=True, timeout=60)
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)
        output = self.folder / f'{case}.webm'
        self.assertTrue(output.is_file(), result.stdout)
        return output, result.stdout

    def probe(self, file, stream, *options):
        return json.loads(subprocess.check_output(
            [FFPROBE, '-v', 'error', '-select_streams', stream, *options, '-of', 'json', str(file)],
            text=True, timeout=15))

    def packets(self, file, stream):
        result = self.probe(file, stream, '-show_packets', '-show_data_hash', 'sha256')
        return [packet['data_hash'] for packet in result['packets']]

    def test_compatible_tracks_merge_directly_without_video_or_audio_transcoding(self):
        video = 'video-vp9.webm'
        audio = 'audio-opus.webm'
        output, stdout = self.download('copy', (video, 'vp9'), (audio, 'opus'))
        self.assertIn('[Merger] Merging formats into', stdout)
        self.assertNotIn('Converting video from', stdout)
        self.assertEqual(self.packets(self.folder/video, 'v:0'), self.packets(output, 'v:0'))
        self.assertEqual(self.packets(self.folder/audio, 'a:0'), self.packets(output, 'a:0'))

    def test_incompatible_tracks_merge_to_mkv_then_convert_to_valid_webm(self):
        output, stdout = self.download('convert', ('video-avc.mp4', 'avc1'), ('audio-aac.m4a', 'mp4a'))
        self.assertIn('Converting video from mkv to webm', stdout)
        video = self.probe(output, 'v:0', '-show_entries', 'stream=codec_name')
        audio = self.probe(output, 'a:0', '-show_entries', 'stream=codec_name')
        self.assertIn(video['streams'][0]['codec_name'], {'vp8', 'vp9', 'av1'})
        self.assertIn(audio['streams'][0]['codec_name'], {'opus', 'vorbis'})


if __name__ == '__main__':
    unittest.main()

