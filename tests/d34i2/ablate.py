# SPDX-License-Identifier: Apache-2.0
"""Run from tests/d34i1/expanded. Offline, no generated inputs."""
import csv
import sys
import campaign as prior


def audit():
    targets = prior.read('cases')
    catalog = prior.read('catalog')
    engine = {int(r['index']): r for r in prior.read('engine') if r['strategy'] == 'A'}
    old = {int(r['index']): r for r in prior.read('structured')}
    out = csv.writer(sys.stdout, delimiter='\t', lineterminator='\n')
    out.writerow(['index', 'registration', 'gold', 'privileged', 'unprivileged'])
    for i, t in enumerate(targets):
        if engine[i]['selected'] != '-':
            raise ValueError('baseline changed')
        words = prior.tokens(t['name'] + ' ' + t['description'])
        hits = set(engine[i]['retrieved'].split(','))

        def pool(privileged):
            def rank(c):
                # Force sector equality to remove only that conjunct.
                row = t if privileged else dict(t, domain=c['domain'])
                overlap = words & prior.tokens(c['label'] + ' ' + c['description'])
                return prior.compatible(row, c), c['id'] in hits, len(overlap)
            return [c['id'] for c in sorted(catalog, key=rank, reverse=True)]

        a, b = pool(True), pool(False)
        if a[:16] != old[i]['pool'].split(','):
            raise ValueError('I.1 shortlist drift')
        gold = t['expected']
        ranks = [ids.index(gold) + 1 for ids in (a, b)] if gold != '-' else ['-', '-']
        out.writerow([i, t['registration'], gold, *ranks])


if __name__ == '__main__':
    audit()
