import errno
import contextlib
import io
import importlib.util
import json
import stat
import tempfile
import unittest
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import Mock, patch

spec = importlib.util.spec_from_file_location('kvm_diagnostics', Path(__file__).parents[1] / 'ci-kvm-diagnostics.py')
diagnostics = importlib.util.module_from_spec(spec)
spec.loader.exec_module(diagnostics)


class KvmDiagnosticsTest(unittest.TestCase):
    def device(self):
        result = Mock()
        result.stat.return_value = SimpleNamespace(st_mode=stat.S_IFCHR | 0o660, st_gid=100)
        return result

    def test_missing_node_is_distinct_from_permission_failure(self):
        device = self.device()
        device.stat.side_effect = FileNotFoundError()
        self.assertEqual('missing_device', diagnostics.probe_device(device)['status'])
        with patch.object(diagnostics, 'query_api', side_effect=PermissionError(errno.EACCES, 'denied')):
            result = diagnostics.probe_device(self.device())
        self.assertEqual('permission_denied', result['status'])
        self.assertFalse(result['kvmUsable'])

    def test_regular_file_cannot_impersonate_kvm(self):
        device = self.device()
        device.stat.return_value.st_mode = stat.S_IFREG | 0o666
        with patch.object(diagnostics, 'query_api') as query:
            self.assertEqual('not_character_device', diagnostics.probe_device(device)['status'])
            query.assert_not_called()

    def test_ioctl_failure_and_unsupported_api_do_not_pass(self):
        with patch.object(diagnostics, 'query_api', side_effect=OSError(errno.ENODEV, 'unavailable')):
            self.assertEqual('kvm_api_failed', diagnostics.probe_device(self.device())['status'])
        with patch.object(diagnostics, 'query_api', return_value=11):
            result = diagnostics.probe_device(self.device())
        self.assertEqual('unsupported_api', result['status'])
        self.assertFalse(result['kvmUsable'])

    def test_api_available_does_not_claim_native_execution_or_acceptance(self):
        with patch.object(diagnostics, 'query_api', return_value=12):
            self.assertTrue(diagnostics.probe_device(self.device())['kvmUsable'])
        with patch.object(diagnostics.platform, 'system', return_value='Linux'), \
                patch.object(diagnostics.platform, 'machine', return_value='x86_64'), \
                patch.object(diagnostics, 'probe_device', return_value=dict(kvmUsable=True, status='api_available', apiVersion=12)):
            result = diagnostics.collect()
        self.assertFalse(result['deviceAcceptance'])
        self.assertEqual(0, result['nativeTestsExecuted'])

    def test_other_platforms_do_not_attempt_linux_ioctl(self):
        with patch.object(diagnostics.platform, 'system', return_value='Windows'), patch.object(diagnostics, 'probe_device') as probe:
            self.assertEqual('unsupported_platform', diagnostics.collect()['status'])
            probe.assert_not_called()

    def test_required_mode_fails_and_persists_diagnostic_without_private_metadata(self):
        result = dict(kvmUsable=False, status='missing_device', apiVersion=None, deviceAcceptance=False, nativeTestsExecuted=0)
        with tempfile.TemporaryDirectory() as directory, patch.object(diagnostics, 'collect', return_value=result), \
                contextlib.redirect_stdout(io.StringIO()):
            output = Path(directory) / 'result.json'
            self.assertEqual(1, diagnostics.main(['--output', str(output), '--require']))
            self.assertEqual(result, json.loads(output.read_text(encoding='utf-8')))
            self.assertEqual(0, diagnostics.main(['--output', str(output)]))


if __name__ == '__main__':
    unittest.main()
