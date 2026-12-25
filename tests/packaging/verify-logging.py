# SPDX-License-Identifier: Apache-2.0
"""Exercise the packaged server logging policy with Java 27 and a disposable log directory."""
from datetime import datetime, timedelta, timezone
import gzip
import json
import os
from pathlib import Path
import subprocess
import tempfile

TARGET = Path(__file__).resolve().parents[2] / "libraries/karabakom-server/target"
CP = os.pathsep.join([str(next(TARGET.glob("karabakom-server-*.jar"))), str(TARGET / "lib/*")])
JAVA = Path(os.environ["JAVA_HOME"]) / "bin/java"
PROBE = """
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

class Probe {
    public static void main(String[] args) throws Exception {
        var log = LoggerFactory.getLogger("org.karabakom.application.test");
        var audit = LoggerFactory.getLogger("org.karabakom.security.audit");
        MDC.put("sensitive", "DO_NOT_COPY");
        audit.atInfo().addKeyValue("correlation", "run\\r\\nnext").addKeyValue("code", "AUDIT_ONLY").log("MCP discovery decision");
        for (int i = 0; i < Integer.parseInt(args[0]); i++)
            log.atInfo().addKeyValue("correlation", java.util.UUID.randomUUID()).log("DISCOVERY_SEARCH");
        log.atError().setCause(new Exception("DO_NOT_COPY")).log("TEST_ERROR");
        ((ch.qos.logback.classic.LoggerContext) LoggerFactory.getILoggerFactory()).stop();
    }
}
"""


def run(root, main, count, **settings):
    env = {k: v for k, v in os.environ.items() if not k.startswith("KARABAKOM_LOG_")}
    env.update({"KARABAKOM_LOG_" + k: str(v) for k, v in settings.items()})
    return subprocess.run([JAVA, "-cp", CP, main, str(count)], cwd=root, env=env,
                          capture_output=True, text=True, timeout=60)


def verify(root):
    source = root / "Probe.java"
    source.write_text(PROBE, encoding="utf-8")
    result = run(root, source, 1)
    result.check_returncode()
    assert not list(root.glob("*.log"))
    assert [json.loads(line)["message"] for line in result.stdout.splitlines()] == [
        "DISCOVERY_SEARCH", "TEST_ERROR"]
    assert "correlation=run_next code=AUDIT_ONLY MCP discovery decision" in result.stderr
    assert "DO_NOT_COPY" not in result.stdout

    settings = dict(DIR=root, NAME="operations", SIZE_MB=1, CAP_MB=2, DAYS=3)
    current = root / "operations.log"
    now = datetime.now(timezone.utc)
    yesterday = now - timedelta(days=1)
    current.write_text("previous day\n", encoding="utf-8")
    os.utime(current, (yesterday.timestamp(), yesterday.timestamp()))
    expired = root / f"operations.{now - timedelta(days=6):%Y-%m-%d}.0.log.gz"
    expired.write_bytes(gzip.compress(b"expired"))
    result = run(root, source, 12000, **settings)
    result.check_returncode()
    assert not expired.exists()
    archives = sorted(root.glob("operations.*.log.gz"))
    assert len(archives) >= 3
    assert gzip.decompress(archives[0].read_bytes()) == b"previous day\n"
    contents = b"".join(gzip.decompress(p.read_bytes()) for p in archives[1:]) + current.read_bytes()
    assert contents == result.stdout.encode()
    assert b"AUDIT_ONLY" not in contents and b"DO_NOT_COPY" not in contents
    assert sum(1 for line in contents.splitlines() if json.loads(line)["level"] == "INFO") == 12000

    # A previous archive inside the age window exceeds the total compressed budget.
    large = root / f"operations.{now - timedelta(days=2):%Y-%m-%d}.0.log.gz"
    large.write_bytes(gzip.compress(os.urandom(2200000)))
    result = run(root, source, 1, LEVEL="ERROR", **settings)
    result.check_returncode()
    assert json.loads(result.stdout)["message"] == "TEST_ERROR"
    assert "AUDIT_ONLY" in result.stderr
    assert not large.exists()
    assert sum(p.stat().st_size for p in root.glob("operations.*.log.gz")) <= 2 * 1024**2

    result = run(root, "org.karabakom.mcp.McpApplication", "INVALID_ARGUMENT", **settings)
    assert result.returncode != 0
    event = json.loads(result.stdout.splitlines()[-1])
    assert event["message"] == "SERVER_START_FAILED"
    assert {"exception": "java.lang.IllegalArgumentException"} in event["kvpList"]
    assert "INVALID_ARGUMENT" not in current.read_text(encoding="utf-8")


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as work:
        verify(Path(work))
    print("PASS console, audit separation, rotation, gzip, retention, archive cap, level and startup failure")
