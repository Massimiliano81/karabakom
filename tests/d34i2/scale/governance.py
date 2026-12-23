# SPDX-License-Identifier: Apache-2.0
"""Isolated snapshot simulation. No trust in provider-proposed identity links."""
from dataclasses import dataclass, replace


@dataclass(frozen=True)
class Resource:
    source: str
    iri: str
    parent: str
    label: str = 'limit'
    datatype: str = 'decimal'
    version: int = 1
    authorized: bool = True
    active: bool = True


def retrieve(resources, editions, redirects, context):
    pool = {}
    for term in resources:
        if not (term.active and term.authorized and editions.get(term.source) == term.version):
            continue
        if term.iri in pool and pool[term.iri] != term:
            raise ValueError('conflicting identity')
        pool[term.iri] = term
    ids = set()
    for iri, term in pool.items():
        canonical = redirects.get(iri, iri)
        target = pool.get(canonical)
        if not target or canonical in redirects or (
                term.parent, term.datatype) != (target.parent, target.datatype):
            raise ValueError('invalid canonical map')
        if term.datatype == 'decimal' and 'limit' in term.label.split():
            ids.add(canonical)
    return sorted(ids, key=lambda iri: (pool[iri].parent not in context, iri))


def run():
    base = Resource('commons', 'a', 'funds')
    other = Resource('operations', 'b', 'pressure')
    duplicate = Resource('other', 'c', 'funds', 'credit limit')
    sources = {'commons': 1, 'operations': 1, 'other': 1}
    full = [base, other, duplicate, base, replace(base, iri='d', active=False),
            replace(base, iri='e', authorized=False), replace(base, iri='f', version=2),
            replace(base, iri='g', datatype='date')]
    assert retrieve(full, {'commons': 1}, {}, set()) == ['a']
    assert retrieve(full, sources, {}, set()) == ['a', 'b', 'c']
    for context, expected in [(set(), ['a','b']), ({'pressure'}, ['b','a']),
                              ({'funds','pressure'}, ['a','b'])]:
        assert retrieve(full, sources, {'c':'a'}, context) == expected
        assert retrieve(full[::-1], sources, {'c':'a'}, context) == expected
    for bad in [{'c':'e'}, {'c':'b'}, {'a':'c','c':'a'}]:
        try:
            retrieve(full, sources, bad, set())
        except ValueError:
            continue
        raise AssertionError('unsafe redirect')
    try:
        retrieve(full + [replace(other, iri='a')], sources, {}, set())
    except ValueError:
        return
    raise AssertionError('ambiguous resource')


if __name__ == '__main__':
    if not __debug__:
        raise RuntimeError('assertions required')
    run()
    print('PASS')
