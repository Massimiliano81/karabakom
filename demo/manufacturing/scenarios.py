# SPDX-License-Identifier: Apache-2.0
"""Render recorded examples locally. No provider calls or Registry writes."""
import argparse
from datetime import datetime, timedelta
import json
import math
from pathlib import Path


def utc(value):
    if not value.endswith("Z") or "T" not in value:
        raise ValueError(f"Expected UTC timestamp {value}")
    return datetime.fromisoformat(value[:-1] + "+00:00")


def validate(data):
    snapshot = utc(data["asOf"])
    plants, lines, assets, orders = {}, set(), set(), set()
    if not data["lines"]:
        raise ValueError("Empty manufacturing snapshot")
    for line in data["lines"]:
        plant, key = line["plantId"], line["productionLineId"]
        if plants.setdefault(plant, line["plantName"]) != line["plantName"]:
            raise ValueError(f"Inconsistent name for {plant}")
        if key in lines or not line["equipment"]:
            raise ValueError(f"Duplicate or empty line {key}")
        lines.add(key)
        for asset in line["equipment"]:
            code = asset["equipmentId"]
            measured = utc(asset["measuredAt"])
            if code in assets or measured > snapshot:
                raise ValueError(f"Duplicate equipment or future reading for {code}")
            assets.add(code)
            if not all(math.isfinite(asset[k]) for k in ("vibration", "bearingTemperature")) or asset["vibration"] < 0:
                raise ValueError(f"Invalid measurement for {code}")
            mode = asset["mode"]
            order = asset.get("order")
            window = asset.get("maintenanceWindow")
            duration = asset.get("estimatedDurationMinutes")
            if mode == "Monitor":
                if {"order", "maintenanceWindow", "estimatedDurationMinutes", "maintenancePlanDescription"} & asset.keys():
                    raise ValueError(f"Monitoring only for {code}")
                continue
            if (mode not in ("Preventive", "Corrective") or type(duration) is not int
                    or duration < 1 or not asset["maintenancePlanDescription"].strip()):
                raise ValueError(f"Invalid plan for {code}")
            if "maintenanceWindow" in asset:
                start = utc(window["availableFrom"])
                if start < snapshot or start + timedelta(minutes=duration) > utc(window["availableUntil"]):
                    raise ValueError(f"Intervention outside the available window for {code}")
            if "order" in asset:
                oid = order["workOrderId"]
                if oid in orders or not measured <= utc(order["createdAt"]) <= snapshot:
                    raise ValueError(f"Duplicate order or inconsistent dates for {oid}")
                orders.add(oid)
                if order["status"] != ("Scheduled" if window else "Open"):
                    raise ValueError(f"Order and schedule disagree for {oid}")


def pick(record, *keys):
    return {key: record[key] for key in keys}


def examples(line, asset):
    identity = pick(asset, "equipmentId")
    records = [pick(item, "equipmentId", "equipmentName", "equipmentType") for item in line["equipment"]]
    detail = pick(asset, "equipmentId", "equipmentName", "equipmentType", "manufacturerName")
    yield "ListProductionLineEquipment", pick(line, "plantId", "productionLineId"), {"equipmentRecords": records}
    yield "GetEquipmentDetails", identity, detail | pick(line, "plantId", "productionLineName")
    assessment = pick(asset, "diagnosticAssessmentText", "diagnosticSeverity")
    yield ("analyzeEquipmentCondition", identity | pick(asset, "vibration", "bearingTemperature"),
           assessment | pick(asset, "equipmentCondition", "recommendedAction"))
    recommendation = {"maintenanceRecommendation": asset["recommendedAction"],
                      "maintenancePriority": asset["maintenancePriority"]}
    estimate = {}
    if asset["mode"] != "Monitor":
        estimate = pick(asset, "estimatedDurationMinutes")
    yield "recommendMaintenanceAction", identity | assessment, recommendation | estimate
    if not estimate:
        return

    window = asset.get("maintenanceWindow")
    context = identity | ({"maintenanceWindow": window} if window else {})
    plan = pick(asset, "maintenancePlanDescription")
    if asset["mode"] == "Preventive":
        suggested = {"recommendedStartAt": window["availableFrom"]} if window else {}
        yield "planPreventiveMaintenance", context | assessment, plan | estimate | suggested
    else:
        yield "coordinateCorrectiveMaintenance", context | recommendation, plan
    if "order" not in asset:
        return
    order = asset["order"]
    request = identity | estimate | {"maintenanceDescription": plan["maintenancePlanDescription"],
                                    "priority": recommendation["maintenancePriority"]}
    if window:
        request["plannedStart"] = window["availableFrom"]
    yield "createMaintenanceWorkOrder", request, order
    yield "getMaintenanceWorkOrder", pick(order, "workOrderId"), request | pick(order, "workOrderId", "status")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--equipment", help="Print all example exchanges for one equipment ID")
    args = parser.parse_args()
    data = json.loads(Path(__file__).with_name("scenarios.json").read_text(encoding="utf-8"))
    validate(data)
    if args.equipment is None:
        print("Manufacturing snapshot", data["asOf"])
    for line in data["lines"]:
        if args.equipment is None:
            print(line["plantName"], "/", line["productionLineName"])
        for asset in line["equipment"]:
            if args.equipment is not None:
                if asset["equipmentId"] == args.equipment:
                    calls = [{"operation": op, "request": req, "response": res}
                             for op, req, res in examples(line, asset)]
                    print(json.dumps({"asOf": data["asOf"], "measuredAt": asset["measuredAt"],
                                      "examples": calls}, indent=2))
                    return
            else:
                order = asset.get("order", {})
                state = asset["mode"]
                if order:
                    state += f" / {order['workOrderId']} {order['status']}"
                elif state != "Monitor":
                    state += " / Proposed"
                print(" ", asset["equipmentId"], asset["equipmentName"], "-",
                      asset["equipmentCondition"], "/", state)
    if args.equipment is not None:
        parser.error("Unknown equipment ID")


if __name__ == "__main__":
    main()
