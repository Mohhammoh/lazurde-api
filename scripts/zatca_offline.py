#!/usr/bin/env python3
"""Run the official local Fatoorah CLI against a synthetic XML fixture.

The CLI output is deliberately not interpreted as regulatory approval.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile
from datetime import datetime, timezone


def run_check(cli, xml, timeout=60):
    xml = Path(xml).resolve(strict=True)
    if not xml.is_file() or xml.suffix.lower() != '.xml':
        raise ValueError('An XML fixture is required')
    executable = Path(cli).resolve(strict=True)
    if not executable.is_file() or not os.access(executable, os.X_OK):
        raise ValueError('An executable official CLI is required')
    version = subprocess.run([str(executable), '-v'], capture_output=True, timeout=timeout, check=False)
    if version.returncode != 0 or not version.stdout.strip():
        raise RuntimeError('SDK version command failed')
    result = subprocess.run([str(executable), 'validatexml', '-f', str(xml)], capture_output=True, timeout=timeout, check=False)
    # Preserve a fingerprint only. CLI output can include invoice data.
    return {
        'checkedAt': datetime.now(timezone.utc).isoformat(),
        'sdkVersionOutputSha256': hashlib.sha256(version.stdout).hexdigest(),
        'xmlSha256': hashlib.sha256(xml.read_bytes()).hexdigest(),
        'outputSha256': hashlib.sha256(result.stdout + result.stderr).hexdigest(),
        'exitCode': result.returncode,
        'regulatoryStatus': 'NOT_VALIDATED',
        'assessment': 'REQUIRES_SDK_RESULT_REVIEW',
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--cli', required=True)
    parser.add_argument('--xml', required=True)
    parser.add_argument('--report', required=True, help='New local report file')
    args = parser.parse_args()
    try:
        report = run_check(args.cli, args.xml)
        # Exclusive creation avoids overwriting existing evidence.
        with open(args.report, 'x', encoding='utf-8') as output:
            json.dump(report, output, indent=2)
            output.write('\n')
    except (OSError, ValueError, RuntimeError, subprocess.TimeoutExpired):
        parser.exit(1, 'Offline SDK check could not be completed.\n')
    # A CLI exit code alone cannot establish validation success.
    return 1


if __name__ == '__main__':
    raise SystemExit(main())
