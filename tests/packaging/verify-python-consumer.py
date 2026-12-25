# SPDX-License-Identifier: Apache-2.0
"""Run the installed wheel against the existing protected four-provider fixture."""
from karabakom_consumer import Client, RestClient, KarabakomError
from consumer_scenarios import fixture, check


if __name__ == '__main__':
    if not __debug__:
        raise RuntimeError('Assertions required')
    fixture.run('native', verification=lambda api: check(api, Client, RestClient, KarabakomError))
