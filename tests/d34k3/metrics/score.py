# SPDX-License-Identifier: Apache-2.0
"""Offline operation and association scoring using the K.2.B primary ledgers."""
import csv
import json
from collections import Counter
from pathlib import Path

HERE = Path(__file__).resolve().parent
SOURCE = HERE.parents[1] / 'd34k2b'


def read(stem):
    with (SOURCE / (stem + '.csv')).open(encoding='utf8', newline='') as stream:
        return list(csv.DictReader(stream))


def write(stem, rows):
    with (HERE / (stem + '.tsv')).open('w', encoding='utf8', newline='') as stream:
        writer = csv.DictWriter(stream, fieldnames=rows[0], delimiter='\t', lineterminator='\n')
        writer.writeheader()
        writer.writerows(rows)


def items():
    fields = 'dataset split domain reg protocol role name expected strong selected'.split()
    for source in ('new', 'holdout', 'frozen', 'pairs', 'stress'):
        for row in read(source + '-results'):
            if row['arm'] == 'B2' and not row['variant']:
                yield {field: row[field] for field in fields}



ROLES = ('cap', 'input', 'output')


def classify(op, column):
    states = ['gap' if x[column] == '-' else 'right' if x[column] == x['expected']
              else 'wrong' for x in op]
    if any(x['expected'] == '-' for x in op):
        category = 'F'
    elif states[0] != 'right':
        category = 'E' if states[0] == 'gap' else 'D'
    elif 'wrong' in states:
        category = 'C'
    else:
        category = 'B' if 'gap' in states else 'A'
    return dict(category=category, **dict(zip(ROLES, states, strict=True)))


def operations(rows):
    with (SOURCE.parent / 'd34k/cases.tsv').open(encoding='utf8') as stream:
        plant = {(x['reg'], x['role']): x for x in csv.DictReader(stream, delimiter='\t')
                 if x['domain'] == 'plant'}
    fixtures = json.loads((SOURCE / 'benchmark.json').read_text(encoding='utf8'))
    independent = {x['id']: x for x in fixtures['scenarios']}
    for start in range(0, len(rows), 3):
        op = rows[start:start+3]
        dataset, reg = op[0]['dataset'], op[0]['reg']
        assert [x['role'] for x in op] == ['CAPABILITY', 'PARAMETER', 'OUTPUT']
        assert all((x['dataset'], x['reg']) == (dataset, reg) for x in op)
        assert all(x['strong'] in ('-', x['selected']) for x in op)
        groups = [dataset]
        if dataset == 'new':
            original = independent[reg]
            assert original['holdout'] == (op[0]['split'] == 'holdout')
            assert original['domain'] == op[0]['domain']
            for x, y in zip(op, original['associations'], strict=True):
                assert (x['name'], x['expected']) == (y['name'], y['expected'] or '-')
            groups.extend([original['domain'], op[0]['split'], op[0]['split']+'/'+original['domain']])
            if original['control']:
                groups.append('new/'+original['control'])
        if dataset == 'frozen':
            for x in op:
                original = plant[reg, x['role']]
                assert (x['name'], x['expected']) == (original['name'], original['expected'])
            groups.extend(['frozen/'+original['split'], 'frozen/'+original['scenario']])
        for arm, column in [('English3', 'strong'), ('B2', 'selected')]:
            yield groups, dict(dataset=dataset, reg=reg, arm=arm, **classify(op, column))


def percent(num, den):
    return round(100*num/den, 2) if den else 'NA'


def summarize(group, arm, ops):
    n = len(ops)
    categories = Counter(x['category'] for x in ops)
    row = dict(group=group, arm=arm, n=n, **{c: categories[c] for c in 'ABCDEF'})
    row['oneGap'] = sum(x['category'] == 'B' and [x['input'], x['output']].count('gap') == 1
                        for x in ops)
    row['capRightWithPropertyGap'] = sum(x['cap'] == 'right' and 'gap' in (x['input'], x['output'])
                                         for x in ops)
    row['wrongComplete'] = sum(x['category'] != 'A' and 'gap' not in x.values() for x in ops)
    for role in (*ROLES, 'all'):
        counts = Counter(x[k] for x in ops for k in (ROLES if role == 'all' else [role]))
        for key in ('right', 'wrong', 'gap'):
            row[role+key.capitalize()] = counts[key]
        row[role+'RatePct'] = percent(counts['right'], sum(counts.values()))
        row[role+'PrecisionPct'] = percent(counts['right'], counts['right']+counts['wrong'])
    row.update({c+'Pct': percent(categories[c], n) for c in 'ABCDEF'})
    return row


def verify_incumbents(rows):
    """Rejoin the editorial split before comparing all archived deterministic passes."""
    scenarios = json.loads((SOURCE / 'benchmark.json').read_text(encoding='utf8'))['scenarios']
    order = {s['id']: i for i, s in enumerate(scenarios)}
    for dataset in ('new', 'frozen', 'pairs', 'stress'):
        selected = [r for r in rows if r['dataset'] == dataset]
        if dataset == 'new':
            selected.sort(key=lambda r: order[r['reg']])
        with (SOURCE / (dataset + '.tsv')).open(encoding='utf8') as stream:
            passes = list(csv.DictReader(stream, delimiter='\t'))
        for repeat in ('0', '1', '2'):
            assert [r['strong'] for r in selected] == [
                r['selected'] for r in passes if r['pass'] == repeat]


def main():
    rows = list(items())
    verify_incumbents(rows)
    groups = {}
    detail = []
    for labels, op in operations(rows):
        detail.append(op)
        suffix = '/negative' if op['category'] == 'F' else '/positive'
        for label in labels:
            for group in (label, label+suffix):
                groups.setdefault((group, op['arm']), []).append(op)
    assert len({(x['dataset'], x['reg'], x['arm']) for x in detail}) == len(detail) == 524
    summary = [summarize(*key, ops) for key, ops in groups.items()]
    prior = {x['group']: x for x in read('metrics') if x['arm'] == 'B2'}
    for row in summary:
        if row['arm'] == 'B2' and row['group'] in prior:
            reference = prior[row['group']]
            for field, key in [('n','n'), ('A','complete'), ('wrongComplete','wrongComplete'),
                               ('allRight','right'), ('allWrong','wrong'), ('allGap','gaps')]:
                assert row[field] == int(reference[key]), (row['group'], field)
    write('items', rows)
    write('operations', detail)
    write('summary', summary)


if __name__ == '__main__':
    main()
