# SPDX-License-Identifier: Apache-2.0
"""Exercise the governed authority and quantitative duration fixtures through both live adapters."""
import datetime
import importlib.util
import json
import os
from pathlib import Path
import tempfile
import time

import qualify

spec = importlib.util.spec_from_file_location("mcp_client", qualify.HERE.parent / "verify-mcp.py")
client = importlib.util.module_from_spec(spec)
spec.loader.exec_module(client)


class Parity:
    """Compare successive reads at a fixed fixture head with stable grants and provider leases."""

    def __init__(self):
        self.port = client.port()
        self.resource = f"https://127.0.0.1:{self.port}/mcp"
        self.tokens = {}

    def configuration(self):
        return f'  mcp: {{version: 1, enabled: true, port: {self.port}, resource-uri: "{self.resource}"}}\n'

    def launcher(self, duration):
        jars = sorted((client.TARGET / "lib").glob("*.jar"))
        if duration:
            native = qualify.artifact(qualify.ROOT / "ontology/karabakom-ontology")
            edition = next((qualify.ROOT / "ontology/edition-0.2/target").glob("*.jar"))
            jars = [edition if jar.name == native.name else jar for jar in jars]
        cp = os.pathsep.join(map(str, [qualify.artifact(client.TARGET.parent), *jars]))
        return ["-cp", cp, qualify.HERE.parent / "McpFoundationCheck.java"]

    def compare(self, context, actor, arguments, rest):
        for _ in range(35):
            code, _, data = client.protocol(context, self.resource, "tools/call", self.tokens[actor],
                                             "semantic_search", arguments)
            if code == 429:
                time.sleep(2)
                continue
            result = json.loads(data)["result"]
            if result.get("isError") and result["content"][0]["text"] == "RATE_LIMITED":
                time.sleep(2)
                continue
            assert code == 200 and not result.get("isError"), (code, result.get("content", [])[:1])
            actual = result["structuredContent"]
            assert json.loads(result["content"][0]["text"]) == actual
            expected = dict(rest)
            times = [datetime.datetime.fromisoformat(r.pop("evaluatedAt").replace("Z", "+00:00"))
                     for r in (expected, actual)]
            assert times[0] <= times[1] and actual == expected
            print("GOVERNED_PARITY", actor, actual["snapshot"],
                  [len(actual[k]) for k in ("compatible", "conditional", "rejected")], flush=True)
            return
        raise AssertionError("Shared search budget did not reopen")


if __name__ == "__main__":
    for profile in ("duration", "authority"):
        with tempfile.TemporaryDirectory(prefix="karabakom-mcp-" + profile) as work:
            qualify.run(Path(work), gold_set=True, parity=Parity(), **{profile: True})
    print("Packaged governed authority and duration parity passed.", flush=True)
