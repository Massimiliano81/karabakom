# SPDX-License-Identifier: Apache-2.0
"""Detached, reviewed synthetic projections only. Requires new explicit live authority."""
import json
from pathlib import Path
import sys
import time
from run import digest, request, root

pins = {
    'positive':['23c23c4cb8d481da8ca5771d0aeb4abbccb95a093d0ee8dc823736a323a42461',
                '3614ff8148964f0746a35d629eea9a9f563232bbee956d0ba33a2b6fdcead92e'],
    'negative':['32996460f83269a821d129eda80c88621b5c7c590ff339defd3beac991f293d9',
                'e15d6c9f5598c5ee56791c44357f0073fa87e14593b12a0a6e354bf337ee2804']}
if len(sys.argv)!=3 or sys.argv[2]!='--authorized-live':
    raise SystemExit('offline by default')
props = {k:dict(type='string') for k in ('target','candidate','outcome','explanation')}
item = dict(type='object',properties=props,required=list(props),additionalProperties=False)
fmt = dict(type='json_schema',json_schema=dict(name='review',strict=True,
           schema=dict(type='array',items=item)))
with (root/'pipeline.jsonl').open('x') as ledger:
    for kind, allowed in pins.items():
        folder = Path(sys.argv[1])/kind
        for i in range(1,7 if kind=='positive' else 5):
            text = (folder/str(i)).read_text()
            if digest(text)!=allowed[int(i>1)]:
                raise RuntimeError('projection drift')
            system,data = text.split(chr(0))
            body = json.dumps(dict(model='qwen4',temperature=0,max_tokens=512,stream=False,response_format=fmt,
                chat_template_kwargs=dict(enable_thinking=False),
                messages=[dict(role='system',content=system),dict(role='user',content=data)]))
            tick = time.perf_counter()
            obj = request(body)
            ms = round(1000*(time.perf_counter()-tick),2)
            choice, = obj['choices']
            usage = obj['usage']
            if choice['finish_reason']!='stop' or not 0<=usage['completion_tokens']<=512:
                raise ValueError('incomplete')
            raw = choice['message']['content']
            answer, = json.loads(raw)
            row = dict(kind=kind,i=i,sha=digest(body),model=obj['model'],ms=ms,
                       prompt=usage['prompt_tokens'],completion=usage['completion_tokens'],
                       outcome=answer['outcome'],candidate=answer['candidate'])
            if row['outcome'] not in ('MATCH','AMBIGUOUS','NO_MATCH','INSUFFICIENT_EVIDENCE') or row['candidate'] not in ('','t0c0'):
                raise ValueError('shape')
            print(json.dumps(row),file=ledger,flush=True)
            (folder/f'{i}.reply').write_text(f"{row['prompt']}\n{row['completion']}\n"+raw.replace('\n',' ').replace('\r',' '),encoding='utf8')
