#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""OpenAPI 3.1 validator for docs/02-design/API-001.openapi.yaml (needs openapi-spec-validator)."""
import json,sys
try:
    from openapi_spec_validator import validate
except Exception as e:
    print('SKIP: openapi-spec-validator not installed:', e); sys.exit(2)
p='docs/02-design/API-001.openapi.yaml'
d=json.load(open(p,encoding='utf-8'))
validate(d)
ops=sum(1 for pi in d['paths'].values() for o in pi.values() if isinstance(o,dict))
ids={o.get('x-api-id') for pi in d['paths'].values() for o in pi.values() if isinstance(o,dict) and o.get('x-api-id')}
print('OPENAPI_VALID', 'ops=',ops,'api_ids=',len(ids),'error_codes=',len(d['info'].get('x-error-codes',[])))

