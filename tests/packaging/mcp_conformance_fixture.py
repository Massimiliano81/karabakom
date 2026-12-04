# SPDX-License-Identifier: Apache-2.0
"""Build a disposable catalog overlay for the SDK missing-capability scenario.

Prepend the returned directory only to the fixture JVM classpath. The packaged
listener still constructs the SDK transport, authenticates the request and resolves
the tool against the consumer's concept-read grant. The diagnostic handler returns
constant text. Its sampling prerequisite exercises negotiation without sampling.
"""
import os
from pathlib import Path
import subprocess


def build_overlay(root, scratch, java, classpath, process_env):
    """Compile the synthetic catalog in an empty directory outside the source tree."""
    root = Path(root).resolve()
    scratch = Path(scratch).resolve()
    if scratch.is_relative_to(root):
        raise ValueError("Fixture output must be outside the source tree")
    scratch.mkdir(exist_ok=False)
    owner = root / "libraries/karabakom-mcp-server/src/main/java/org/karabakom/mcp/SemanticTools.java"
    source = owner.read_text(encoding="utf-8")
    registration = "        var schemas = new SearchSchemas();"
    permission = 'case "semantic_concepts" -> "concepts:read";'
    if source.count(registration) != 1 or source.count(permission) != 1:
        raise ValueError("Review the catalog registration and authorization boundary")
    probe = '''        var capabilityProbe = Tool.builder("test_missing_capability", Map.of("type", "object")).build();
        catalog.put(capabilityProbe.name(), McpSyncTool.of(capabilityProbe, ClientCapabilities.builder().sampling().build(),
                (context, request) -> McpSyncResponse.result(CallToolResult.builder()
                        .addContent(TextContent.builder("synthetic capability control").build()).build())));
'''
    # Keep the production lookup, authorization, error mapping and audit code intact.
    source = source.replace(registration, probe + registration)
    source = source.replace(permission, 'case "semantic_concepts", "test_missing_capability" -> "concepts:read";')
    source = source.replace("/**", """/**
 * Test-only catalog for the conditional sampling prerequisite. The additional tool
 * requires the existing concept-read grant and returns a fixed synthetic value.
 * The packaged servlet and admission filter perform their ordinary request checks.
 * This class belongs only on the disposable qualification JVM classpath.
 *""", 1)
    test_source = scratch / owner.name
    test_source.write_text(source, encoding="utf-8")
    subprocess.run([Path(java).with_name("javac"), "-encoding", "UTF-8", "-cp", classpath,
                    "-d", scratch, test_source], env=process_env, check=True)
    return os.pathsep.join((str(scratch), classpath))
