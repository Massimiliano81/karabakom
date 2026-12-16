# D40 industrial maintenance demonstration sources

These are synthetic provider-authored contract sources for the governed D40
fixture. They describe one manufacturing maintenance scenario. Values below are
illustrative examples, not live measurements or execution results.

| Fact | Synthetic example |
| --- | --- |
| Plant | North Manufacturing Plant (`PLANT-01`) |
| Production line | Packaging Line 3 |
| Equipment | Cooling Water Pump P-204 (`EQ-P204`), centrifugal pump |
| Manufacturer | Northstar Industrial Systems |
| Condition | Degraded |
| Vibration | 8.2 mm/s |
| Bearing temperature | 84.5 °C |
| Diagnostic severity | High |
| Recommendation | Inspect and replace the drive-end bearing. |
| Work order | `WO-2026-00482`, priority High |
| Estimated duration | 120 minutes |
| Planned window | 2026-12-18 06:00–08:00 UTC |

The OpenAPI document declares two operations and separate request, success and
error schemas. The MCP listing declares two tools and their input/output
schemas; it does not assert server identity or version. The A2A Agent Card
advertises two skills and communication modes. Its separate supplements are
explicit provider-declared schema assertions, not fields inferred from the
skill descriptions. No file contains credentials or operational records.

These sources must be submitted, qualified, independently confirmed and
published by the disposable four-origin fixture before they can be used as
Registry screenshot or qualification evidence. Their presence in this folder
alone does not establish a governed demonstration.
