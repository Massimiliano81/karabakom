# SPDX-License-Identifier: Apache-2.0
"""Keep the four local Manufacturing providers visible while this process runs."""
import argparse
from contextlib import ExitStack, contextmanager
import json
from pathlib import Path
import sys
import time
from uuid import uuid4

import scenarios

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "libraries/karabakom-provider-python/src"))
from karabakom_provider import Client, Instance

OPERATIONS = {
    "industrial-asset-service": {"GetEquipmentDetails", "ListProductionLineEquipment"},
    "equipment-diagnostics": {"AnalyzeEquipmentCondition", "RecommendMaintenanceAction"},
    "maintenance-planning-agent": {"PlanPreventiveMaintenance", "CoordinateCorrectiveMaintenance"},
    "maintenance-management-api": {"CreateMaintenanceWorkOrder", "GetMaintenanceWorkOrder"},
}


def instances(pins):
    data = json.loads(Path(__file__).with_name("scenarios.json").read_text(encoding="utf-8"))
    scenarios.validate(data)
    available = {op[0].upper() + op[1:] for line in data["lines"] for asset in line["equipment"]
                 for op, _, _ in scenarios.examples(line, asset)}
    if pins["providers"].keys() != OPERATIONS.keys():
        raise ValueError("Expected the four Manufacturing providers")
    result = []
    for provider, names in OPERATIONS.items():
        rows = pins["providers"][provider]
        if (not names <= available or len(rows) != len(names)
                or {r["capability"] for r in rows} != {"urn:fixture:work:" + n for n in names}):
            raise ValueError(f"Unexpected operations for {provider}")
        # A lease belongs to one published asset revision. Imported operations
        # can have distinct assets even when they share the same provider.
        assets = {}
        for row in rows:
            assets.setdefault(row["asset"], []).append(row)
        for asset, operations in assets.items():
            result.append((provider, Instance("showcase-" + uuid4().hex, asset,
                                              tuple(op["offering"] for op in operations),
                                              tuple(op["binding"] for op in operations))))
    return result


@contextmanager
def online(origin, pins, token, ca_file=None, selected=None):
    if selected is not None and selected not in OPERATIONS:
        raise ValueError("Unknown Manufacturing provider")
    with ExitStack() as stack:
        sessions = []
        for provider, instance in instances(pins):
            if selected is not None and provider != selected:
                continue
            client = Client(origin, pins["composition"], lambda name=provider: token(name), ca_file=ca_file)
            session = stack.enter_context(client.online(instance))
            if session.check().provider != provider:
                raise RuntimeError(f"Wrong provider identity for {provider}")
            sessions.append((client, session))
        yield sessions


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--pins", type=Path, required=True)
    parser.add_argument("--tokens", type=Path, required=True)
    parser.add_argument("--ca")
    parser.add_argument("--provider", choices=sorted(OPERATIONS), help="Start just one provider")
    parser.add_argument("--origin", choices=("https://localhost:8443", "https://127.0.0.1:8443"),
                        default="https://localhost:8443")
    args = parser.parse_args()
    pins = json.loads(args.pins.read_text(encoding="utf-8"))

    def token(provider):
        return (args.tokens / (provider + ".token")).read_text(encoding="utf-8").strip()

    with online(args.origin, pins, token, args.ca, args.provider) as sessions:
        for name in sorted({session.check().provider for _, session in sessions}):
            print("ACTIVE", name, flush=True)
        print("Press Ctrl+C to deregister.", flush=True)
        try:
            while True:
                time.sleep(2)
                for _, session in sessions:
                    session.check()
        except KeyboardInterrupt:
            pass


if __name__ == "__main__":
    main()
