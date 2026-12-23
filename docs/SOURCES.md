# Source register — reviewed 2026-12-22

- USER-01: pasted request, sections 1–12. Working specification; formal SRS absent.
- USER-02: phase-by-phase work with testing before continuation.
- USER-03: local development identity provider.
- REF-01: attached email PDF, pp. 19 and 23: volumes, entities/applications and UAE purchase scope. P. 19 visually inspected. Not copied into Git because it contains contact and commercial data.
- REG-01: https://zatca.gov.sa/en/e-invoicing/systemsdevelopers/pages/e-invoice-specifications.aspx — official specification index; links the 19 May 2023 XML implementation standard and data dictionary. Document versions must be rechecked before regulatory implementation.
- REG-02: https://zatca.gov.sa/ar/E-Invoicing/SystemsDevelopers/Documents/20230519_ZATCA_Electronic_Invoice_XML_Implementation_Standard_%20vF.pdf — official 72-page XML standard located; detailed rule extraction and fixtures are Phase 4 work, not completed compliance review.
- REG-03: https://zatca.gov.sa/en/E-Invoicing/Introduction/Guidelines/Documents/DEVELOPER-PORTAL-MANUAL.pdf — direct retrieval failed in browsing; indexed official sections describe SDK and sandbox workflows. Full manual must be acquired and reviewed in Phase 4.
- REG-04: https://zatca.gov.sa/en/E-Invoicing/SystemsDevelopers/ComplianceEnablementToolbox/Pages/DownloadSDK.aspx — official SDK distribution. No SDK installed or validation run yet.
- REF-02: https://developer.invoiceq.com/sau/documents/outward-invoice.html — browser fetch failed; direct HTTPS retrieval succeeded. Functional reference for intake, search and document retrieval, not implementation source.
- REF-03: https://developer.invoiceq.com/uae/documents/outward-invoice.html — reviewed; V2 intake, duplicate behavior and document retrieval are reference concepts only. Use original internal contract, not provider field names as domain model.
- TECH-01: https://docs.spring.io/spring-boot/3.5/system-requirements.html — Boot 3.5 / Java compatibility.
- TECH-02: https://springdoc.org/ — springdoc 2.x for Boot 3.x; pin and verify via generated OpenAPI test.
- TECH-03: https://vite.dev/guide/ — Node compatibility and Vite workflow. Actual releases resolved from npm registry, pinned in package.json/lockfile.
- UAE official portal retrieval at https://mof.gov.ae/en/strategic-partnerships/einvoicing/ failed during initial research. Current MoF/FTA/PINT AE specifications and accreditation list are mandatory Phase 7 inputs; no UAE compliance inference made from vendor advertising.

External sources can change. Record document version, review date and downloaded artifact digest when establishing regulatory test fixtures. Technical research is not regulatory sign-off.

Phase 2 references: https://www.keycloak.org/server/containers (development startup and realm import); https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html (JWT resource-server validation); https://java.testcontainers.org/test_framework_integration/junit_5/ (container test lifecycle). Keycloak 26.8.4 was resolved from the official keycloak/keycloak latest GitHub release; keycloak-js 26.2.5 from npm package metadata.
