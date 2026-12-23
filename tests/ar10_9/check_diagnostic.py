# SPDX-License-Identifier: Apache-2.0
"""Exercise the failure export with a synthetic invalid selection, no network."""
import json
import os
from pathlib import Path
import tempfile

import panel

with tempfile.TemporaryDirectory() as work:
    root = Path(work)
    cases = panel.prepare(root)
    panel.replay(root)
    command = panel.compile_trial(root)
    source = (panel.TESTS / 'ar10_9/Rehearse.java').read_text(encoding='utf8')
    source = panel.once(source, 'target+"c0"', 'target+(target.equals("t0") ? "c999" : "c0")')
    (root / 'Rehearse.java').write_text(source, encoding='utf8')
    panel.subprocess.run([panel.runtime()[0] / 'javac', '-cp', command[-1], '-d', root,
                          'Rehearse.java'], cwd=root, check=True)
    # Force the synthetic class even while checking the live output path.
    panel.compile_trial = lambda folder: command + ['org.karabakom.registry.Rehearse']
    previous = Path.cwd()
    try:
        os.chdir(root)
        try:
            panel.run(root, True)
        except SystemExit as error:
            if 'No qualification' not in str(error):
                raise
        else:
            raise AssertionError('invalid choices were accepted')
        data = json.loads(Path('luna-diagnostic.json').read_text(encoding='utf8'))
        assert not data['qualified'] and not Path('luna-panel.json').exists()
        assert len(data['observations']) == 144 and data['counts']['INVALID'] > 0
        assert all(set(key.split(',')) == {'UNLISTED_CANDIDATE'} for key in data['rejection_sites'])
        assert any(row['status'] == 'INVALID' and any(row[key].startswith('MATCH:')
                   for key in ('cap', 'arg', 'result')) for row in data['observations'])
        assert 'Synthetic selection.' not in json.dumps(data)
        print('OFFLINE diagnostic export passed')
    finally:
        os.chdir(previous)
