import importlib.util
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location('zatca_offline', Path(__file__).resolve().parents[1] / 'zatca_offline.py')
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)
sdk_spec = importlib.util.spec_from_file_location('zatca_sdk_check', Path(__file__).resolve().parents[1] / 'zatca_sdk_check.py')
sdk = importlib.util.module_from_spec(sdk_spec)
sdk_spec.loader.exec_module(sdk)


class OfflineCheckTests(unittest.TestCase):
    def test_sdk_assessment_requires_complete_results(self):
        base = b'[XSD] validation result : PASSED\n[EN] validation result : PASSED\n[KSA] validation result : PASSED\n'
        self.assertFalse(sdk.assess(base + b'GLOBAL VALIDATION RESULT = PASSED', 0)[1])
        self.assertTrue(sdk.assess(base + b'[PIH] validation result : PASSED\nGLOBAL VALIDATION RESULT = PASSED', 0)[1])
        self.assertFalse(sdk.assess(base + b'[PIH] validation result : PASSED\n[ERROR]\nGLOBAL VALIDATION RESULT = PASSED', 0)[1])

    def test_signature_cannot_override_missing_or_failed_chain(self):
        stages = b'\n'.join(b'[' + name + b'] validation result : PASSED' for name in
                            [b'XSD', b'EN', b'KSA', b'QR', b'SIGNATURE'])
        for pih in (b'', b'[PIH] validation result : FAILED'):
            self.assertFalse(sdk.assess(stages + b'\n' + pih + b'\nGLOBAL VALIDATION RESULT = PASSED', 0)[1])

    def test_success_exit_does_not_claim_validation(self):
        with tempfile.TemporaryDirectory() as directory:
            xml = Path(directory) / 'synthetic.xml'
            xml.write_text('<test/>')
            with patch.object(module.subprocess, 'run', side_effect=[
                subprocess.CompletedProcess([], 0, b'fixture version', b''),
                subprocess.CompletedProcess([], 0, b'sensitive output', b''),
            ]) as run:
                report = module.run_check('/bin/echo', xml)
            self.assertEqual(report['regulatoryStatus'], 'NOT_VALIDATED')
            self.assertEqual(report['assessment'], 'REQUIRES_SDK_RESULT_REVIEW')
            self.assertNotIn('sensitive output', str(report))
            self.assertEqual(run.call_args.args[0][1:3], ['validatexml', '-f'])

    def test_failed_version_blocks_check(self):
        with tempfile.TemporaryDirectory() as directory:
            xml = Path(directory) / 'synthetic.xml'
            xml.write_text('<test/>')
            with patch.object(module.subprocess, 'run', return_value=subprocess.CompletedProcess([], 1, b'', b'')):
                with self.assertRaises(RuntimeError):
                    module.run_check('/bin/echo', xml)

    def test_non_xml_rejected(self):
        with self.assertRaises(ValueError):
            module.run_check('/bin/echo', __file__)


if __name__ == '__main__':
    unittest.main()
