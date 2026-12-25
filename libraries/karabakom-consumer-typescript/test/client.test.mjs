// SPDX-License-Identifier: Apache-2.0
import test from "node:test";
import assert from "node:assert/strict";
import { Client, RestClient, KarabakomError } from "@karabakom/consumer";

const origin = "https://example.test";
const options = { token: "fixture" };
const query = { composition: "a".repeat(64), capability: "urn:fixture:temperature" };
const empty = { composition: query.composition, snapshot: "s", evaluatedAt: "t", truncated: false,
  compatible: [], conditional: [], rejected: [] };

function candidate(offering) {
  return { provider: "p", asset: "a", offering, capability: query.capability, contract: "contract-" + offering,
    availability: "ACTIVE", evidence: "direct", contractEvidence: [], semanticOutcome: "ESTABLISHED",
    bindingOutcome: "ESTABLISHED", outcome: "ESTABLISHED",
    governance: { code: "ok", outcome: "ESTABLISHED", evidence: [], providerAccess: [] },
    contractAssessment: { conditions: [], outcome: "ESTABLISHED" } };
}

test("HTTPS endpoints and network deadline", () => {
  for (const url of ["http://example.test", origin + "#x", origin + "?q", "https://u:p@x", origin + "/x"])
    assert.throws(() => new RestClient(url, options), TypeError);
  for (const timeoutMs of [0, -1, 0.1, NaN, Infinity])
    assert.throws(() => new Client(origin, { ...options, timeoutMs }), TypeError);
});

test("independent schema flags and catalog mode keep exact wire values", async t => {
  const calls = t.mock.method(globalThis, "fetch", async () => Response.json(empty));
  const client = new RestClient(origin, options);
  for (const extra of [{}, { includeUnavailable: false }, { includeUnavailable: true },
    { requireInputSchema: false, requireOutputSchema: false }, { requireInputSchema: true },
    { requireOutputSchema: true }, { requireInputSchema: true, requireOutputSchema: true }]) {
    const input = { ...query, ...extra };
    await client.search(input);
    const [url, request] = calls.mock.calls.at(-1).arguments;
    assert.equal(url, origin + "/api/v1/discovery/search");
    assert.deepEqual(JSON.parse(request.body), input);
    assert.equal(request.redirect, "manual");
    assert.equal(request.credentials, "omit");
  }
  await assert.rejects(client.search({ ...query, includeUnavailable: 1 }), TypeError);
});

test("rank, hidden binding, unknown availability and empty evidence survive", async t => {
  const page = { ...empty, truncated: true, compatible: [candidate("z"), candidate("a")],
    conditional: [{ ...candidate("c"), availability: "UNKNOWN" }], rejected: [candidate("d")] };
  t.mock.method(globalThis, "fetch", async () => Response.json(page));
  assert.deepEqual(await new RestClient(origin, options).search(query), page);
});

test("no stale result when a revision is replaced and then withdrawn", async t => {
  const pages = [["old", "other"], ["old", "other"], ["new", "other"], ["other"], []];
  const responses = pages.map(names => ({ ...empty, compatible: names.map(candidate) }));
  t.mock.method(globalThis, "fetch", async () => Response.json(responses.shift()));
  const client = new RestClient(origin, options);
  for (const names of pages)
    assert.deepEqual((await client.search(query)).compatible.map(c => c.offering), names);
});

test("new token for each call and no cached success on denial", async t => {
  const tokens = ["first", "second"];
  const calls = t.mock.method(globalThis, "fetch", async (_, init) =>
    init.headers.Authorization === "Bearer first" ? Response.json(empty) :
      Response.json({ code: "DENIED", message: "private" }, { status: 403 }));
  const client = new RestClient(origin, { token: async () => tokens.shift() });
  await client.search(query);
  await assert.rejects(client.search({ ...query, includeUnavailable: true }), error =>
    error instanceof KarabakomError && error.status === 403 && error.code === "DENIED" &&
    !error.message.includes("private"));
  assert.equal(calls.mock.callCount(), 2);
});

test("redirects, authentication, rate and server errors are terminal", async t => {
  const statuses = [302, 307, 401, 429, 503];
  const queue = [...statuses];
  const calls = t.mock.method(globalThis, "fetch", async () => new Response("private", { status: queue.shift() }));
  for (const status of statuses)
    await assert.rejects(new RestClient(origin, options).search(query), { status, code: "HTTP_ERROR" });
  assert.equal(calls.mock.callCount(), statuses.length);
});

test("invalid responses never return a partial page", async t => {
  const queue = [{}, { ...empty, composition: "another" }, { ...empty, compatible: [candidate("ok"), {}] },
    { ...empty, rejected: null }, { ...empty, truncated: "false" }];
  t.mock.method(globalThis, "fetch", async () => Response.json(queue.shift()));
  while (queue.length) await assert.rejects(new RestClient(origin, options).search(query), { code: "INVALID_RESPONSE" });
});

test("oversized responses are rejected", async t => {
  t.mock.method(globalThis, "fetch", async () => new Response("x".repeat(4194305)));
  await assert.rejects(new RestClient(origin, options).search(query), { code: "RESPONSE_TOO_LARGE" });
});

test("MCP correlation and tool errors", async t => {
  const calls = t.mock.method(globalThis, "fetch", async (_, request) => {
    const { id } = JSON.parse(request.body);
    return Response.json({ jsonrpc: "2.0", id: calls.mock.callCount() ? id : "wrong",
      result: { isError: true, content: [{ text: "RATE_LIMITED" }] } });
  });
  const client = new Client(origin + "/mcp", options);
  await assert.rejects(client.search(query), { code: "INVALID_RESPONSE" });
  await assert.rejects(client.search(query), { code: "RATE_LIMITED" });
});

test("mismatched detail revision is refused", async t => {
  t.mock.method(globalThis, "fetch", async (_, request) => Response.json({
    jsonrpc: "2.0", id: JSON.parse(request.body).id, result: { structuredContent: {
      kind: "CONTRACT", iri: "other", composition: "c", snapshot: "s", parameters: [] } } }));
  await assert.rejects(new Client(origin, options).describe({ kind: "CONTRACT", iri: "expected" }),
    { code: "INVALID_RESPONSE" });
});

test("credential errors are sanitized before any request", async t => {
  const calls = t.mock.method(globalThis, "fetch", async () => Response.json(empty));
  for (const token of ["bad\nvalue", () => { throw new Error("private"); }])
    await assert.rejects(new RestClient(origin, { token }).search(query), error =>
      error instanceof KarabakomError && !error.message.includes("private"));
  assert.equal(calls.mock.callCount(), 0);
});

test("timeout interrupts pending transport", async t => {
  t.mock.method(globalThis, "fetch", (_, { signal }) => new Promise((resolve, reject) => {
    const timer = setTimeout(() => resolve(Response.json(empty)), 200);
    signal.addEventListener("abort", () => { clearTimeout(timer); reject(signal.reason); });
  }));
  await assert.rejects(new RestClient(origin, { ...options, timeoutMs: 5 }).search(query), { code: "TIMEOUT" });
});
