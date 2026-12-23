# SPDX-License-Identifier: Apache-2.0
"""Offline negative and routing checks for I.4 metrics."""
from collections import defaultdict
import unittest

import metrics


class Scoring(unittest.TestCase):
    def setUp(self):
        self.target = dict(name='value',description='',registration='p',reg='op',role='OUTPUT',
                           type='number',expected='x',strong='-',pool=['x','y','s'])
        self.catalog = {k:dict(role='PARAMETER',type='string' if k=='s' else 'number',
                               label=k,description=k,domain='fixture') for k in 'xys'}
        self.operation = dict(self.target,role='CAPABILITY',name='count',type='operation',
                              pool=[],strong='c',expected='c')
        self.catalog['c'] = dict(self.catalog['x'],type='operation',role='CAPABILITY')

    def result(self, *answers):
        tables = defaultdict(list)
        calls = [dict(indices=[0],arm='B' if j==0 else 'R',ms=10,
                      answers=[dict(id=k,why='fixture')] if k else [],
                      status='ok' if k else 'invalid') for j,k in enumerate(answers)]
        metrics.score('test','test',[self.target,self.operation],self.catalog,calls,{},tables)
        return tables['summary'][0]

    def test_false_complete(self):
        self.assertEqual(self.result('y')['wrongComplete'],1)
        self.target.update(expected='-')
        self.assertEqual(self.result('x')['wrongComplete'],1)
        self.assertEqual(self.result('-')['correctTriage'],1)
        self.assertEqual(self.result(None)['abstainCorrect'],0)

    def test_integrity(self):
        for k in ('s','unlisted'):
            with self.subTest(candidate=k):
                summary = self.result(k)
                self.assertEqual(summary['rejected'], 1)
                self.assertEqual(summary['falseTriage'], 1)

    def test_second(self):
        corrected = self.result('-','x')
        self.assertEqual(corrected['correctComplete'],1)
        self.assertEqual(corrected['serialMs'],20)
        with self.assertRaises(AssertionError):
            self.result('y','x')
        self.target.update(strong='x')
        with self.assertRaises(AssertionError):
            self.result('x')

    def test_agreement(self):
        x = dict(id='x',why='fixture')
        self.assertEqual(metrics.agree(x,x)['id'],'x')
        self.assertEqual(metrics.agree(x,dict(x,id='y'))['id'],'-')
        self.assertIsNone(metrics.agree(None,x))


if __name__ == '__main__':
    unittest.main()
