# SPDX-License-Identifier: Apache-2.0
"""Optional OpenAI Agents SDK integration for read-only discovery."""
import asyncio

from agents import function_tool

from . import Client, RestClient


def discovery_tools(rest: RestClient, mcp: Client | None = None):
    """Use one set per conversation. Only describe revisions returned in that session."""
    contracts = {}

    def failure(ctx, error):
        return {'error': 'Discovery failed. Stop and report the failure.'}

    @function_tool(failure_error_function=failure)
    async def explore(offset: int = 0) -> dict:
        """List authorized output and input meanings. Start at zero and follow next_offset."""
        choices = await asyncio.to_thread(rest.choices)
        entries = [(kind, iri, label) for kind in ('outputs', 'inputs')
                   for iri, label in sorted(choices[kind].items())]
        if offset < 0 or offset > len(entries):
            return {'error': 'Invalid offset'}
        return {'meanings': [dict(kind=k, iri=i, label=l) for k, i, l in entries[offset:offset+40]],
                'next_offset': offset + 40 if offset + 40 < len(entries) else None}

    @function_tool(failure_error_function=failure)
    async def discover(output_iri: str, input_iris: list[str]) -> dict:
        """Search live services using exact IRIs from explore. Use [] for unspecified inputs."""
        choices = await asyncio.to_thread(rest.choices)
        if (output_iri not in choices['outputs'] or len(input_iris) > 32
                or any(i not in choices['inputs'] for i in input_iris)):
            return {'error': 'Unknown or excessive meanings. Explore again.'}
        query = {'composition': choices['composition'], 'outputs': [{'meaning': output_iri}],
                 'maxResults': choices['maxResults']}
        if input_iris:
            query['inputs'] = [{'meaning': i} for i in input_iris]
        result = await asyncio.to_thread(rest.search, query)
        if result['snapshot'] != choices['snapshot']:
            return {'error': 'Catalog changed. Explore again.'}
        summary = {'truncated': result['truncated']}
        for group in ('compatible', 'conditional', 'rejected'):
            summary[group] = [{key: row[key] for key in
                               ('provider', 'capability', 'offering', 'contract', 'availability')}
                              for row in result[group]]
            if group != 'rejected' and mcp is not None:
                for row in result[group]:
                    contracts[row['contract']] = (result['composition'], result['snapshot'])
        return summary

    tools = [explore, discover]
    if mcp is not None:
        @function_tool(failure_error_function=failure)
        async def describe(contract: str) -> dict:
            """Read visible parameter references for a contract returned by discover."""
            revision = contracts.get(contract)
            if revision is None:
                return {'error': 'Discover this contract first.'}
            detail = await asyncio.to_thread(mcp.describe, {'kind': 'CONTRACT', 'iri': contract})
            if revision != (detail['composition'], detail['snapshot']):
                return {'error': 'Catalog changed. Discover again.'}
            return {'parameters': detail['parameters']}

        tools.append(describe)
    return tools
