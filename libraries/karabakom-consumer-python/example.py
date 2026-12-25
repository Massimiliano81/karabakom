# SPDX-License-Identifier: Apache-2.0
"""Search a live installation for an exact capability. Never invoke a provider."""
import os
import sys
from karabakom_consumer import Client, KarabakomError

client = Client(os.environ['KB_MCP_URL'], os.environ['KB_TOKEN'],
                ca_file=os.getenv('KB_CA_FILE'), timeout=10)
try:
    result = client.search({'composition': os.environ['KB_COMPOSITION'],
                            'capability': os.environ['KB_CAPABILITY']})
    for item in result['compatible']:
        print(item['offering'], item['availability'])
        contract = client.describe({'kind': 'CONTRACT', 'iri': item['contract']})
        if (contract['composition'], contract['snapshot']) != (result['composition'], result['snapshot']):
            sys.exit('Catalog changed. Search again.')
        print('Visible parameters', contract['parameters'])
    for item in result['conditional']:
        print('Check requirements', item['offering'], item['availability'])
    print('Compatible', len(result['compatible']), 'Conditional', len(result['conditional']),
          'Rejected', len(result['rejected']), 'Truncated', result['truncated'])
except KarabakomError as exc:
    sys.exit(str(exc))
