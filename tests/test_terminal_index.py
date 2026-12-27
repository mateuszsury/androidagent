"""Termux lock refreshes must select a complete record regardless of index order."""
import gzip
import importlib.util
from pathlib import Path
import shutil
import subprocess
import unittest
from unittest.mock import patch

SPEC = importlib.util.spec_from_file_location(
    'prepare_terminal', Path(__file__).resolve().parents[1] / 'tools/prepare-terminal.py')
TERMINAL = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(TERMINAL)


def index(*records):
    blocks = ['\n'.join(f'{key}: {value}' for key, value in record.items()) for record in records]
    return TERMINAL.deb_index(gzip.compress(('\n\n'.join(blocks) + '\n').encode()))


class TerminalIndexTests(unittest.TestCase):
    @unittest.skipUnless(shutil.which('dpkg'), 'Debian version comparison requires dpkg')
    def test_newest_record_wins_in_either_order(self):
        for older, newer in [('2.42.4', '2.42.4-1'), ('1.0-9', '1.0-10'),
                             ('2.0~rc1', '2.0'), ('9.0', '1:1.0')]:
            old = {'Package': 'util-linux', 'Version': older, 'Filename': 'old.deb',
                   'SHA256': 'a' * 64, 'Depends': 'libsmartcols'}
            new = {'Package': 'util-linux', 'Version': newer, 'Filename': 'new.deb',
                   'SHA256': 'b' * 64, 'Depends': 'libsmartcols, libmount'}
            for first, last in [(new, old), (old, new)]:
                with self.subTest(first=first['Version'], last=last['Version']):
                    self.assertEqual(index(first, last)['util-linux'], new)

    def test_distinct_packages_do_not_invoke_dpkg(self):
        one = {'Package': 'libmount', 'Version': '1.0'}
        two = {'Package': 'libblkid', 'Version': '1.0'}
        with patch.object(subprocess, 'run') as run:
            self.assertEqual(index(one, two), {'libmount': one, 'libblkid': two})
            run.assert_not_called()

    def test_comparison_error_stops_refresh(self):
        with patch.object(subprocess, 'run', return_value=subprocess.CompletedProcess(['dpkg'], 2)):
            with self.assertRaises(subprocess.CalledProcessError):
                index({'Package': 'pkg', 'Version': '1'}, {'Package': 'pkg', 'Version': '2'})


if __name__ == '__main__':
    unittest.main()
