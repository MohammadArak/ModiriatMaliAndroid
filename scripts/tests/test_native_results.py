import importlib.util
import tempfile
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location('native_gate', Path(__file__).parents[1] / 'ci-check-native-results.py')
gate = importlib.util.module_from_spec(spec)
spec.loader.exec_module(gate)


class NativeResultsTest(unittest.TestCase):
    def test_missing_failed_and_skipped_evidence_is_rejected(self):
        required = {('pkg.DatabaseTest', 'preservesRows')}
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            with self.assertRaises(ValueError):
                gate.verify(root, required)
            result = root / 'TEST-device.xml'
            for detail in ('', '<failure/>', '<error/>', '<skipped/>'):
                name = 'differentTest' if not detail else 'preservesRows'
                result.write_text(f'<testsuite><testcase classname="pkg.DatabaseTest" name="{name}">{detail}</testcase></testsuite>', encoding='utf-8')
                with self.assertRaises(ValueError):
                    gate.verify(root, required)
            result.write_text('<testsuite><testcase classname="pkg.DatabaseTest" name="preservesRows"/></testsuite>', encoding='utf-8')
            self.assertEqual(1, gate.verify(root, required))

    def test_source_discovery_requires_every_current_native_test(self):
        root = Path(__file__).parents[2] / 'app/src/androidTest'
        required = gate.required_tests(root)
        self.assertEqual(115, len(required))
        self.assertEqual(14, len({name for name, _ in required}))

    def test_timeout_annotated_test_is_required_and_missing_execution_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / 'ExampleTest.kt').write_text(
                'package pkg\nclass ExampleTest {\n@Test fun plain() {}\n'
                '@Test(timeout = 5000)\nfun timed() {}\n}', encoding='utf-8')
            required = gate.required_tests(root)
            self.assertEqual({('pkg.ExampleTest', 'plain'), ('pkg.ExampleTest', 'timed')}, required)
            (root / 'TEST-results.xml').write_text(
                '<testsuite><testcase classname="pkg.ExampleTest" name="plain"/></testsuite>', encoding='utf-8')
            with self.assertRaises(ValueError):
                gate.verify(root, required)


if __name__ == '__main__':
    unittest.main()
