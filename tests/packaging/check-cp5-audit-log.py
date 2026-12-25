"""Check the packaged CP5D default Security audit sink for intake and qualification."""
import re
import sys
from pathlib import Path

lines = Path(sys.argv[1]).read_text(encoding="utf-8").splitlines()
events = [line for line in lines if "org.karabakom.security.audit" in line
          and "Provider security decision" in line]
if not events:
    raise AssertionError("Packaged Security audit sink emitted no events")

identifier = r"[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"
header = re.compile(rf"event=({identifier}) timestamp=\S+ correlation=({identifier}|null) "
                    r"code=([A-Z_]+) issuer=\S+ (?:subject=\S+ )?client=([a-z0-9-]+|null) "
                    r"provider=([a-z0-9-]+|null) operation=([A-Z_]+|null) resource=(\S+)")
parsed = []
for number, line in enumerate(events, start=1):
    match = header.search(line)
    if not match or any(secret in line for secret in
            ("Bearer ", "documentBase64", "payloadBase64", "PRIVATE KEY", "OrchestrateInternalWork")):
        raise AssertionError(f"Malformed or unredacted Security audit event #{number}")
    parsed.append(match.groups())
if len({event[0] for event in parsed}) != len(parsed):
    raise AssertionError("Duplicate Security audit event identity")

for provider in ("native", "api", "mcp", "a2a"):
    if not any(event[1] != "null" and event[2] == "AUTHORIZED"
               and event[3] == provider + "-client" and event[4] == provider
               and event[5] == "CREATE" for event in parsed):
        raise AssertionError(f"Missing correlated {provider} registration authorization")
if not any(event[1] != "null" and event[2] == "AUTHORIZED"
           and event[3] == "application-assessor" and event[5] == "VALIDATE"
           for event in parsed):
    raise AssertionError("Missing correlated automatic qualification authorization")
if not any(event[2] == "POLICY_ACTIVATED" and
           re.fullmatch(r"policy:sha256:[0-9a-f]{64}", event[6]) for event in parsed):
    raise AssertionError("Missing redacted policy activation")

print(f"CP5 SECURITY AUDIT logEvents={len(parsed)} providers=4 qualification=true "
      "correlated=true redacted=true")
