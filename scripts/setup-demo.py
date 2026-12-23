#!/usr/bin/env python3
"""Provision one synthetic local operator after Keycloak and core backend are running."""
from pathlib import Path
import json, subprocess, urllib.request, urllib.parse, urllib.error, uuid
root = Path(__file__).resolve().parent.parent
values = dict(line.split('=',1) for line in (root/'.env').read_text().splitlines() if line and not line.startswith('#'))
base = 'http://127.0.0.1:8180'
data = urllib.parse.urlencode({'client_id':'admin-cli','grant_type':'password','username':values['KEYCLOAK_ADMIN_USER'],'password':values['KEYCLOAK_ADMIN_PASSWORD']}).encode()
req = urllib.request.Request(base+'/realms/master/protocol/openid-connect/token',data=data)
with urllib.request.urlopen(req, timeout=20) as r: token=json.load(r)['access_token']
headers={'Authorization':'Bearer '+token,'Content-Type':'application/json'}
url=base+'/admin/realms/lazurde-dev/users'
with urllib.request.urlopen(urllib.request.Request(url+'?username=demo.operator&exact=true',headers=headers),timeout=20) as r: users=json.load(r)
if not users:
    payload={'username':'demo.operator','enabled':True,'firstName':'Synthetic','lastName':'Operator','email':'demo.operator@example.invalid','emailVerified':True,'credentials':[{'type':'password','temporary':False,'value':values['DEV_USER_PASSWORD']}]}
    with urllib.request.urlopen(urllib.request.Request(url,data=json.dumps(payload).encode(),headers=headers),timeout=20) as r: subject=r.headers['Location'].rsplit('/',1)[1]
else: subject=users[0]['id']
# Strict UUID parsing and psql variable quoting; passwords are never put on a command line.
subject=str(uuid.UUID(subject))
sql="""INSERT INTO app_user(id,issuer,subject,display_name,enabled,platform_admin)
VALUES (gen_random_uuid(),'http://127.0.0.1:8180/realms/lazurde-dev',:'subject','Synthetic Operator',true,true)
ON CONFLICT(issuer,subject) DO NOTHING;
"""
subprocess.run(['docker','compose','-f','compose.yaml','-f','compose.core.yaml','exec','-T','postgres','psql','-v','ON_ERROR_STOP=1','-v','subject='+subject,'-U',values['POSTGRES_USER'],'-d',values['POSTGRES_DB']],input=sql,text=True,cwd=root,check=True,stdout=subprocess.DEVNULL)
print('Synthetic operator provisioned. Username: demo.operator. Password is DEV_USER_PASSWORD in .env.')
