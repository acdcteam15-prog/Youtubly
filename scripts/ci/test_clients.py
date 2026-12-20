import json
import tempfile
import unittest
from pathlib import Path

import clients

YTDLP = """
    'ios': {'INNERTUBE_CONTEXT': {'client': {'clientName': 'IOS', 'clientVersion': '9.9'}}},
    # "Made for kids" videos aren't available with this client
    'visionos': {
        'INNERTUBE_CONTEXT': {
            'client': {
                'clientName': 'VISIONOS',
                'clientVersion': '1.07',
                'deviceMake': 'Apple',
                'deviceModel': 'RealityDevice17,1',
                'userAgent': 'Mozilla/5.0 (Macintosh; Intel Mac OS X 15_7_3) Safari/605.1.15',
                'osName': 'visionOS',
                'osVersion': '26.7.1',
            },
        },
        'INNERTUBE_CONTEXT_CLIENT_NAME': 101,
        'REQUIRE_JS_PLAYER': False,
    },
    'mweb': {'INNERTUBE_CONTEXT': {'client': {'clientName': 'MWEB'}}},
"""

IOS_PRODUCER = """
    'ios_producer': {
        'INNERTUBE_CONTEXT': {
            'client': {
                'clientName': 'IOS_PRODUCER',
                'clientVersion': '0.150.1',
                'deviceMake': 'Apple',
                'deviceModel': 'iPhone16,2',
                'userAgent': 'com.google.ios.youtubeproducer/0.150.1 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)',
                'osName': 'iPhone',
                'osVersion': '18.3.2.22D82',
            },
        },
        'INNERTUBE_CONTEXT_CLIENT_NAME': 92,
        'REQUIRE_JS_PLAYER': False,
    },
"""

NEWPIPE = """
    static final String VISIONOS_CLIENT_ID = "101";
    static final String VISIONOS_CLIENT_NAME = "VISIONOS";
    static final String VISIONOS_CLIENT_VERSION = "1.08";
    static final String VISIONOS_DEVICE_MODEL = "RealityDevice17,1";
    static final String VISIONOS_VERSION = "26.7.1.23P100";
    static final String VISIONOS_USER_AGENT_VERSION = "26_7_1";
"""


class ClientsTest(unittest.TestCase):
    def setUp(self):
        self.dir = Path(tempfile.mkdtemp())
        (self.dir / "base.py").write_text(YTDLP)
        (self.dir / "Constants.java").write_text(NEWPIPE)

    def build(self, previous=None, ytdlp=True, newpipe=True):
        return clients.build(
            str(self.dir / "base.py") if ytdlp else None,
            str(self.dir / "Constants.java") if newpipe else None,
            previous or {},
        )

    def test_reads_both_sources(self):
        web, app = self.build()
        self.assertEqual((web["id"], web["clientVersion"], web["clientId"], web["host"]), ("visionos-web", "1.07", "101", "www"))
        self.assertEqual(web["osVersion"], "26.7.1")
        self.assertEqual((app["id"], app["clientVersion"], app["host"], app["appStyle"]), ("visionos-app", "1.08", "gapis", True))
        self.assertEqual(app["userAgent"], "com.google.visionos.youtube/1.08(RealityDevice17,1; U; CPU visionOS 26_7_1 like Mac OS X; US)")

    def test_reads_the_kids_video_client_last(self):
        (self.dir / "base.py").write_text(YTDLP + IOS_PRODUCER)
        web, app, kids = self.build()
        self.assertEqual((kids["id"], kids["clientName"], kids["clientId"], kids["host"]), ("ios-producer", "IOS_PRODUCER", "92", "www"))
        self.assertEqual(kids["clientVersion"], "0.150.1")
        self.assertEqual(kids["osName"], "iPhone")
        self.assertNotIn("appStyle", kids)

    def test_unreadable_source_keeps_previous_profile(self):
        previous = {"profiles": self.build()}
        (self.dir / "base.py").write_text("# refactored: the visionos client moved elsewhere")
        web, app = self.build(previous)
        self.assertEqual(web["clientVersion"], "1.07")   # kept from the previous file
        self.assertEqual(app["id"], "visionos-app")

    def test_nothing_readable_and_no_previous_gives_nothing(self):
        (self.dir / "base.py").write_text("")
        (self.dir / "Constants.java").write_text("")
        self.assertEqual(self.build(), [])

    def test_values_the_app_would_reject_are_not_written(self):
        (self.dir / "base.py").write_text(YTDLP.replace("'clientName': 'VISIONOS'", "'clientName': 'visionos'"))
        ids = [p["id"] for p in self.build()]
        self.assertEqual(ids, ["visionos-app"])

    def test_unchanged_run_does_not_rewrite(self):
        out = self.dir / "out.json"
        args = ["--ytdlp", str(self.dir / "base.py"), "--newpipe", str(self.dir / "Constants.java"), "--out", str(out)]
        import sys
        old = sys.argv
        try:
            sys.argv = ["clients.py", *args, "--today", "2026-01-01"]
            self.assertEqual(clients.main(), 0)
            first = out.read_text()
            sys.argv = ["clients.py", *args, "--today", "2027-02-02"]
            self.assertEqual(clients.main(), 0)
            self.assertEqual(out.read_text(), first)       # same profiles: file (and its date) untouched
            self.assertEqual(json.loads(first)["updated"], "2026-01-01")
        finally:
            sys.argv = old


if __name__ == "__main__":
    unittest.main()
