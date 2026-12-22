# Technology selection

| Component | Initial selection | Reason / validation |
|---|---|---|
| Java | 21 language/runtime target; local build currently JDK 24 | LTS deployment target; compatible with Boot 3.5 |
| Spring Boot | 3.5.16 | Stable 3.5 line, mature JPA/security ecosystem; Maven repository availability checked |
| Maven | >=3.6.3, tested local 3.10.2 | Boot parent manages dependency versions |
| Spring Security/OAuth2 | Boot-managed | Established JWT verifier; no custom token cryptography |
| Spring Data/Hibernate | Boot-managed, Phase 2 | Transactional persistence |
| Flyway/PostgreSQL driver | Boot-managed, Phase 2 | Versioned PostgreSQL migrations |
| PostgreSQL | 17 container major | Supported relational platform; pin tested image digest before pilot |
| springdoc | 2.8.17 | Boot 3 generation; verify actual OpenAPI at build/test |
| React / React DOM | 19.3.1 | Stable npm release resolved at setup |
| TypeScript | 7.1.2 | Strict type checking |
| Vite / React plugin | 8.4.5 / 6.4.0 | Development proxy and reproducible frontend build |
| Vitest / Testing Library | 5.1.2 / 16.3.3 | UI behavior and service-failure tests |
| pnpm | 11.25.0 | Available local package manager, committed lockfile |
| Node | >=22.12; local 24.22.3 | Vite runtime compatibility |
| JUnit/Mockito/Testcontainers | Boot-managed, Testcontainers in Phase 2 | Real database and auth-negative integration tests |
| Identity provider | Local Keycloak candidate, Phase 2 | User-selected local development auth; OIDC/PKCE |
| XML/crypto | Select in Phase 4 against SDK | JDK XML APIs/JAXB and Bouncy Castle are candidates, not yet implemented |

Do not mix current Boot 4 springdoc 3 artifacts into the Boot 3 build. Exact frontend transitive versions are recorded in pnpm-lock.yaml; backend dependency management is pinned through the Boot parent. Production release requires dependency/license scans, SBOM and support-window review; latest release is not automatically a security certification. Container tags are development defaults until digest-pinned and scanned.
