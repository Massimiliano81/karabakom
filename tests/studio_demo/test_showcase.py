# SPDX-License-Identifier: Apache-2.0
"""Offline invariants for the Manufacturing demonstration."""
import json
from pathlib import Path
import unittest

DATA = Path(__file__).resolve().parents[2] / "demo" / "manufacturing"


def read(name):
    return json.loads((DATA / (name + ".json")).read_text(encoding="utf-8"))


def schema(message):
    return message["content"]["application/json"]["schema"]


class Showcase(unittest.TestCase):
    def test_equipment_identity(self):
        native = read("equipment-native")
        listing = native["listOutput"]["properties"]["equipmentRecords"]
        self.assertEqual(set(native["listInput"]["required"]), {"plantId", "productionLineId"})
        self.assertEqual(set(listing["items"]["required"]), {"equipmentId", "equipmentName"})
        self.assertEqual(set(native["detailOutput"]["required"]),
                         {"equipmentId", "equipmentName", "equipmentType", "plantId"})
        self.assertEqual(native["detailInput"]["required"], ["equipmentId"])
        self.assertEqual(listing["items"]["properties"]["equipmentId"],
                         native["detailInput"]["properties"]["equipmentId"])

    def test_diagnostics_and_planning(self):
        tools = {t["name"]: t for t in read("equipment-diagnostics-tools")["result"]["tools"]}
        skills = {s["id"] for s in read("maintenance-planning-agent")["skills"]}
        preventive = read("plan-preventive-maintenance-supplement")
        corrective = read("coordinate-corrective-maintenance-supplement")
        self.assertEqual(skills, {preventive["skillId"], corrective["skillId"]})
        analyze = tools["analyzeEquipmentCondition"]
        recommend = tools["recommendMaintenanceAction"]
        self.assertTrue({"diagnosticAssessmentText", "diagnosticSeverity"}
                        <= set(analyze["outputSchema"]["required"]))
        # Equipment identity comes from the original request.
        for producer, consumer in ((analyze, recommend), (analyze, preventive), (recommend, corrective)):
            output = producer["outputSchema"]
            request = consumer["inputSchema"]
            for field in request["required"]:
                source = producer["inputSchema"] if field == "equipmentId" else output
                self.assertIn(field, source["required"])
                self.assertEqual(source["properties"][field], request["properties"][field])

    def test_work_order_revisions(self):
        catalog = read("catalog")["concepts"]
        terms = {"urn:fixture:work:" + t["local"] for t in catalog}
        self.assertEqual(len(terms), len(catalog))
        first = read("maintenance-management-openapi")
        second = read("maintenance-management-openapi-v2")
        self.assertEqual([d["info"]["version"] for d in (first, second)], ["2.1.0", "2.2.0"])
        for document in (first, second):
            paths = document["paths"]
            post = paths["/maintenance/work-orders"]["post"]
            get = paths["/maintenance/work-orders/{workOrderId}"]["get"]["responses"]
            created = schema(post["responses"]["201"])["properties"]
            detail = schema(get["200"])
            for fields in (schema(post["requestBody"])["properties"], detail["properties"]):
                self.assertEqual(fields["estimatedDurationMinutes"]["minimum"], 1)
            for message, term in ((post["responses"]["400"], "MaintenanceValidationError"),
                                  (get["404"], "MaintenanceWorkOrderNotFound")):
                identifier = "urn:fixture:work:" + term
                self.assertIn(identifier, terms)
                self.assertEqual(schema(message)["properties"]["error"]["x-karabakom"], [identifier])
        self.assertNotIn("createdAt", detail["required"])
        self.assertEqual(detail["properties"].pop("createdAt"), created["createdAt"])
        self.assertEqual(first["paths"], second["paths"])


if __name__ == "__main__":
    unittest.main()
