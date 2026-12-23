#!/usr/bin/env python3
"""Run a local ZATCA SDK CLI with an isolated, temporary configuration."""
import argparse
import hashlib
import json
import os
import re
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET


def assess(output, exit_code):
    stages = {}
    for stage in ('XSD', 'EN', 'KSA', 'PIH', 'QR', 'SIGNATURE'):
        matches = re.findall(rb'\[' + stage.encode() + rb'\] validation result\s*:\s*(PASSED|FAILED)', output)
        stages[stage] = matches[-1].decode() if matches else 'MISSING'
    global_pass = b'GLOBAL VALIDATION RESULT = PASSED' in output
    required = ('XSD', 'EN', 'KSA')
    security_pass = stages['PIH'] == 'PASSED'
    passed = exit_code == 0 and global_pass and all(stages[s] == 'PASSED' for s in required) and security_pass and b'[ERROR]' not in output
    return stages, passed


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--sdk', type=Path, required=True)
    parser.add_argument('--xml', type=Path, required=True)
    parser.add_argument('--report', type=Path, required=True)
    parser.add_argument('--previous-hash', help='Expected PIH from the locked local device chain')
    parser.add_argument('--java', default='java')
    parser.add_argument('--signed-output', type=Path,
                        help='Generate a signed synthetic fixture with the SDK sample certificate')
    parser.add_argument('--show-synthetic-output', action='store_true',
                        help='Display raw CLI output for synthetic fixtures only')
    args = parser.parse_args()
    sdk = args.sdk.resolve(strict=True)
    xml = args.xml.resolve(strict=True)
    jar = sdk / 'Apps/cli-3.0.8-jar-with-dependencies.jar'
    java = [args.java, '-Xms16m', '-Xmx192m', '-XX:+UseSerialGC', '-XX:ActiveProcessorCount=2', '-jar', str(jar)]
    metadata = json.loads((sdk / 'Apps/global.json').read_text())
    if metadata['version'] != '3.0.8':
        parser.error('Unsupported SDK version')
    config = json.loads((sdk / 'Configuration/config.json').read_text())
    paths = {
        'xsdPath': 'Data/Schemas/xsds/UBL2.1/xsd/maindoc/UBL-Invoice-2.1.xsd',
        'enSchematron': 'Data/Rules/schematrons/CEN-EN16931-UBL.xsl',
        'zatcaSchematron': 'Data/Rules/schematrons/20210819_ZATCA_E-invoice_Validation_Rules.xsl',
        'certPath': 'Data/Certificates/cert.pem',
        'privateKeyPath': 'Data/Certificates/ec-secp256k1-priv-key.pem',
        'pihPath': 'Data/PIH/pih.txt',
        'inputPath': 'Data/Input',
        'usagePathFile': 'Configuration/usage.txt',
    }
    for key, relative in paths.items():
        target = sdk / relative
        if not target.exists():
            parser.error('SDK installation is incomplete')
        config[key] = str(target)
    with tempfile.TemporaryDirectory(prefix='lazurde-sdk-') as temp:
        pih = Path(temp) / 'pih.txt'
        pih.write_text(args.previous_hash if args.previous_hash else Path(config['pihPath']).read_text())
        config['pihPath'] = str(pih)
        config_path = Path(temp) / 'config.json'
        config_path.write_text(json.dumps(config))
        config_path.chmod(0o600)
        env = dict(os.environ, SDK_CONFIG=str(config_path), FATOORA_HOME=str(sdk / 'Apps'))
        if args.signed_output:
            # The sample signer intermittently exits without creating a file.
            # Retry only local signing in an isolated folder. Validation failures are final.
            for attempt in range(3):
                signed = Path(temp) / f'signed-{attempt}.xml'
                signing = subprocess.run(java + ['--globalVersion', metadata['version'],
                                          '-certpassword', metadata['certPassword'], '-invoice', str(xml),
                                          '-sign', '-qr', '-signedInvoice', str(signed)],
                                         env=env, cwd=temp, capture_output=True, timeout=120, check=False)
                if signed.exists() or signing.returncode != -9:
                    break
            if args.show_synthetic_output:
                print((signing.stdout + signing.stderr).decode('utf-8', errors='replace'))
            if signing.returncode != 0 or b'[ERROR]' in signing.stdout + signing.stderr or not signed.is_file():
                failure = signing.stdout + signing.stderr
                categories = re.findall(rb'[A-Za-z]{2,50}(?:Exception|Error)\b',failure)
                hints = [s for s in ('certificate', 'denied', 'failed to load', 'not found', 'invalid', 'already exists', 'no such file', 'permission', 'config', 'unsupported', 'java.lang', 'unable', 'signing time', 'encoding', 'could not', 'memory', 'usage', 'password', 'parse') if s.encode() in failure.lower()]
                parser.error('SDK signing did not produce a usable synthetic output. Diagnostic ' +
                             str((signing.returncode, signed.exists(), categories[:3], hints))[:240])
            with args.signed_output.open('xb') as destination:
                destination.write(signed.read_bytes())
            xml = args.signed_output.resolve()
        result = subprocess.run(java + ['--globalVersion', metadata['version'],
                                 '-certpassword', metadata['certPassword'], '-invoice', str(xml), '-validate'],
                                env=env, cwd=temp, capture_output=True, timeout=120, check=False)
    output = result.stdout + result.stderr
    stages, passed = assess(output, result.returncode)
    if passed:
        root = ET.parse(xml).getroot()
        type_code = root.find('{*}InvoiceTypeCode')
        simplified = type_code is not None and type_code.get('name', '').startswith('02')
        if simplified:
            passed = passed and stages['QR'] == 'PASSED' and stages['SIGNATURE'] == 'PASSED'
    if args.show_synthetic_output:
        print(output.decode('utf-8', errors='replace'))
    report = {'sdkCli': '3.0.8', 'cliSha256': hashlib.sha256(jar.read_bytes()).hexdigest(),
              'xmlSha256': hashlib.sha256(xml.read_bytes()).hexdigest(),
              'outputSha256': hashlib.sha256(output).hexdigest(),
              'xsdValidationStarted': b'Validate XSD for invoice' in output,
              'errorLogged': b'[ERROR]' in output,
              'stages': stages,
              'rules': sorted(set(re.findall(r'\b(?:BR|KSA|EN|UBL)-[A-Z0-9-]{1,40}',output.decode(errors='ignore')))),
              'exitCode': result.returncode, 'regulatoryStatus': 'NOT_VALIDATED',
              'assessment': 'LOCAL_SDK_PASSED' if passed else 'LOCAL_SDK_NOT_PASSED'}
    if passed and args.signed_output:
        digest = root.find(".//{http://www.w3.org/2000/09/xmldsig#}Reference[@Id='invoiceSignedData']/{http://www.w3.org/2000/09/xmldsig#}DigestValue")
        if digest is None or not digest.text:
            parser.error("Signed document has no invoice digest")
        report['documentHash'] = digest.text.strip()
    with args.report.open('x') as output:
        json.dump(report, output, indent=2)
        output.write('\n')
    return 0 if passed else 1


if __name__ == '__main__':
    raise SystemExit(main())
