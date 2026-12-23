# Phase 4 verification

Status: local synthetic SDK gate passed on 2026-12-23. All invoices retain `NOT_VALIDATED` regulatory status. SDK verification does not constitute authority approval.

## Evidence

- `scripts/check-phase4.sh` passed with PostgreSQL 17 Testcontainers and Flyway V3. Maven reported 13 unit tests and 21 integration tests, zero failures, errors or skips.
- The Java mapper generated standard and simplified invoices, credit notes and debit notes. The supplied SDK signed the six synthetic files using its bundled sample material.
- All six passed XSD, EN, KSA and PIH checks. The three simplified variants also passed QR and signature checks. The SDK did not report QR or signature stages for standard variants.
- The deliberately invalid XML failed XSD even though the SDK returned exit code zero. The wrapper checks stage results and the global result.
- PostgreSQL integration tests cover chain reservation, replay, completion, invalid hash rejection and versioned report storage. The report storage service is internal and is not automatically invoked by the standalone CLI.
- Four Python wrapper tests passed. The full gate writes synthetic XML and fingerprint reports to a new temporary directory. The final successful run reported `/tmp/lazurde-phase4.6uEI5a`.

## Versions and limits

The supplied SDK identifies itself as 3.0.8. The CLI SHA-256 is `e0a250bf8871d085ef616ad9865dae70a19c2d3a83d40517a8808561bf403bf2`. The KSA rules SHA-256 is `e911003eba9ad2531789dc96cf15c616316fe8da3b54d16c84a4842cbdd828ff`. The EN rules SHA-256 is `50e283515054c95ec5bd03a937e5dd3f5bf09c2a2e9fd1f4b330c6e4856aaec4`.

The SDK files date to 2022. The official download endpoint returned HTTP 403, so the supplied archive's provenance and coverage of the 2023 standards remain unverified. The draft mapper supports outbound SAR documents with standard-rated lines and no discounts. It requires explicit party, supply, payment and chain data. The SDK runs as a local tool and is not enabled in the application runtime. The chain and report services need orchestration before a complete application workflow exists.

Java 11 was used for the SDK after Java 25 reported unsupported secp256k1. The Temurin 11.0.33.1+1 archive SHA-256 matched the Adoptium API checksum. The backend continues to target Java 21.

## Run

Set `ZATCA_SDK_HOME` to the supplied SDK folder and `ZATCA_JAVA` to the Java 11 executable. Start Docker, source `scripts/local-runtime.sh` when using the local Colima setup, then run `scripts/check-phase4.sh`.

## References

- [ZATCA SDK download and terms](https://zatca.gov.sa/en/E-Invoicing/SystemsDevelopers/ComplianceEnablementToolbox/Pages/DownloadSDK.aspx)
- [XML implementation standard and data dictionary](https://zatca.gov.sa/en/e-invoicing/systemsdevelopers/pages/e-invoice-specifications.aspx)
- [Security features standard](https://zatca.gov.sa/en/E-Invoicing/SystemsDevelopers/Pages/Security-Requirements.aspx)
