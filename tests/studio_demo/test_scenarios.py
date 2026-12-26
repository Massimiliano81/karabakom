# SPDX-License-Identifier: Apache-2.0
"""Check the showcase against provider contracts without publishing test data."""
import json
from pathlib import Path
import sys
import unittest

from jsonschema import Draft202012Validator, FormatChecker

DATA = Path(__file__).resolve().parents[2] / "demo" / "manufacturing"
sys.path.insert(0, str(DATA))
import scenarios


def read(name):
    return json.loads((DATA / (name + ".json")).read_text(encoding="utf-8"))


def contracts():
    native = read("equipment-native")
    result = {"ListProductionLineEquipment": (native["listInput"], native["listOutput"]),
              "GetEquipmentDetails": (native["detailInput"], native["detailOutput"])}
    for tool in read("equipment-diagnostics-tools")["result"]["tools"]:
        result[tool["name"]] = tool["inputSchema"], tool["outputSchema"]
    for name in ("plan-preventive-maintenance", "coordinate-corrective-maintenance"):
        skill = read(name + "-supplement")
        result[skill["skillId"]] = skill["inputSchema"], skill["outputSchema"]

    def body(message):
        return message["content"]["application/json"]["schema"]

    paths = read("maintenance-management-openapi")["paths"]
    post = paths["/maintenance/work-orders"]["post"]
    get = paths["/maintenance/work-orders/{workOrderId}"]["get"]
    result[post["operationId"]] = body(post["requestBody"]), body(post["responses"]["201"])
    parameter, = get["parameters"]
    result[get["operationId"]] = ({"type": "object", "required": [parameter["name"]],
                                   "properties": {parameter["name"]: parameter["schema"]},
                                   "additionalProperties": False}, body(get["responses"]["200"]))
    return result


class Scenarios(unittest.TestCase):
    def test_examples(self):
        data = read("scenarios")
        scenarios.validate(data)
        schemas = contracts()
        seen = set()
        for line in data["lines"]:
            for asset in line["equipment"]:
                calls = {}
                for name, request, response in scenarios.examples(line, asset):
                    with self.subTest(asset=asset["equipmentId"], operation=name):
                        for schema, value in zip(schemas[name], (request, response)):
                            Draft202012Validator(schema, format_checker=FormatChecker()).validate(value)
                        calls[name] = response
                        seen.add(name)
                self.assertEqual("createMaintenanceWorkOrder" in calls, "order" in asset)
                self.assertEqual("planPreventiveMaintenance" in calls, asset["mode"] == "Preventive")
                self.assertEqual("coordinateCorrectiveMaintenance" in calls, asset["mode"] == "Corrective")
                if "order" in asset:
                    detail = calls["getMaintenanceWorkOrder"]
                    self.assertEqual(detail["workOrderId"], asset["order"]["workOrderId"])
                    self.assertEqual(detail["equipmentId"], asset["equipmentId"])
                    self.assertEqual(detail["priority"], asset["maintenancePriority"])
        self.assertEqual(seen, set(schemas))

    def test_reject_inconsistent_schedule_and_duplicate_asset(self):
        data = read("scenarios")
        equipment = data["lines"][0]["equipment"]
        equipment.append(equipment[0])
        with self.assertRaisesRegex(ValueError, "Duplicate equipment"):
            scenarios.validate(data)
        equipment.pop()
        scheduled = next(a for line in data["lines"] for a in line["equipment"]
                         if a.get("order", {}).get("status") == "Scheduled")
        scheduled["estimatedDurationMinutes"] = 24 * 60
        with self.assertRaisesRegex(ValueError, "outside the available window"):
            scenarios.validate(data)


if __name__ == "__main__":
    unittest.main()
