#!/usr/bin/env python3
"""Create local-only random credentials, preserving any existing .env."""
from pathlib import Path
import os
import secrets
root = Path(__file__).resolve().parent.parent
path = root / '.env'
if path.exists():
    raise SystemExit('.env already exists; preserving it. Add any missing settings manually.')
values = {'POSTGRES_DB':'lazurde','POSTGRES_USER':'lazurde','POSTGRES_PASSWORD':secrets.token_urlsafe(32),
          'KEYCLOAK_ADMIN_USER':'dev-admin','KEYCLOAK_ADMIN_PASSWORD':secrets.token_urlsafe(32),
          'DEV_USER_PASSWORD':secrets.token_urlsafe(24)}
fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
with os.fdopen(fd, 'w') as f:
    f.write('# Local synthetic development credentials. Do not share or commit.\n')
    for k,v in values.items(): f.write(f'{k}={v}\n')
print('Created .env with random local credentials (mode 0600); values not printed.')
