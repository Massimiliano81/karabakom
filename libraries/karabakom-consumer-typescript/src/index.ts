// SPDX-License-Identifier: Apache-2.0
import { shapes, type Rule } from "./models.js";
import type { Search, Response as SearchResult, ConceptInput, ConceptOutput, DetailInput, DetailOutput } from "./models.js";
export type * from "./models.js";

export interface Options {
  readonly token: string | (() => string | Promise<string>);
  /** Network deadline, including the response body. Default 10 seconds. */
  readonly timeoutMs?: number;
}

export class KarabakomError extends Error {
  readonly code: string;
  readonly status: number | undefined;

  constructor(code: string, status?: number) {
    super(status === undefined ? code : "HTTP " + status + " " + code);
    this.name = "KarabakomError";
    this.code = code;
    this.status = status;
  }
}

function object(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

// Validate the entire projection before handing any group to the caller.
function matches(value: unknown, rule: Rule): boolean {
  if (Array.isArray(rule)) return typeof value === "string" && rule.includes(value);
  if (typeof rule === "object") return Array.isArray(value) && value.every(item => matches(item, rule.list));
  if (rule === "integer") return Number.isSafeInteger(value);
  if (rule === "boolean" || rule === "string") return typeof value === rule;
  const fields = shapes[rule];
  if (!fields || !object(value)) return false;
  return Object.entries(fields).every(([key, child]) => {
    const optional = key.endsWith("?");
    const name = optional ? key.slice(0, -1) : key;
    return Object.hasOwn(value, name) ? matches(value[name], child) : optional;
  }) && Object.keys(value).every(key => !key.endsWith("?") &&
    (Object.hasOwn(fields, key) || Object.hasOwn(fields, key + "?")));
}

function code(value: unknown, fallback: string): string {
  return typeof value === "string" && /^[A-Z][A-Z0-9_]{0,80}$/.test(value) ? value : fallback;
}

function invalid(): never {
  throw new KarabakomError("INVALID_RESPONSE", 200);
}

async function body(response: Response): Promise<unknown> {
  const reader = response.body?.getReader();
  if (!reader) return undefined;
  const decoder = new TextDecoder("utf-8", { fatal: true });
  let bytes = 0;
  let text = "";
  try {
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      bytes += value.byteLength;
      if (bytes > 4 * 1024 * 1024) {
        await reader.cancel();
        throw new KarabakomError("RESPONSE_TOO_LARGE", response.status);
      }
      text += decoder.decode(value, { stream: true });
    }
    try { return JSON.parse(text + decoder.decode()); }
    catch { return undefined; }
  } finally {
    reader.releaseLock();
  }
}

const protocol = "2026-07-28";

abstract class Transport {
  readonly #url: string;
  readonly #timeout: number;
  readonly #token: Options["token"];
  readonly #mcp: boolean;

  protected constructor(endpoint: string, options: Options, mcp: boolean) {
    let url: URL;
    try { url = new URL(endpoint); }
    catch { throw new TypeError("Invalid HTTPS endpoint"); }
    if (url.protocol !== "https:" || !/^https:\/\//i.test(endpoint) || url.username || url.password ||
        url.port === "0" || /[?#\\\s]/.test(endpoint) || (!mcp && url.pathname !== "/"))
      throw new TypeError("Expected HTTPS without credentials, query or fragment");
    this.#url = mcp ? url.href : url.origin + "/api/v1/discovery/search";
    this.#mcp = mcp;
    this.#token = options.token;
    this.#timeout = options.timeoutMs ?? 10000;
    if (!Number.isInteger(this.#timeout) || this.#timeout < 1 || this.#timeout > 2147483647)
      throw new TypeError("Invalid timeoutMs");
  }

  async #post(data: string, headers: Record<string, string>, url = this.#url): Promise<unknown> {
    let token: string;
    try { token = typeof this.#token === "function" ? await this.#token() : this.#token; }
    catch { throw new KarabakomError("TOKEN_UNAVAILABLE"); }
    if (typeof token !== "string" || !/^[A-Za-z0-9._~+/-]+=*$/.test(token))
      throw new KarabakomError("INVALID_TOKEN");
    return this.#request(url, { method: "POST", body: data,
      headers: { ...headers, "Content-Type": "application/json", Authorization: "Bearer " + token } });
  }

  async #request(url: string, init: RequestInit): Promise<unknown> {
    const signal = AbortSignal.timeout(this.#timeout);
    try {
      const response = await fetch(url, {
        ...init, redirect: "manual", credentials: "omit", cache: "no-store", signal
      });
      const value = await body(response);
      if (response.status !== 200)
        throw new KarabakomError(code(object(value) ? value.code : undefined, "HTTP_ERROR"), response.status);
      if (!/^application\/json(?:\s*;|$)/i.test(response.headers.get("content-type") ?? "")) invalid();
      return value;
    } catch (error) {
      if (error instanceof KarabakomError) throw error;
      throw new KarabakomError(signal.aborted ? "TIMEOUT" : "TRANSPORT_ERROR");
    }
  }

  protected async readIndex(): Promise<Bootstrap> {
    if (this.#mcp) throw new TypeError("Bootstrap requires the REST origin");
    const url = new URL("/.well-known/karabakom", this.#url);
    const value = await this.#request(url.href, { method: "GET", headers: { Accept: "application/json" } });
    if (!object(value) || value.version !== "1" || value.authentication !== "/api/v1/auth/configuration" ||
        !object(value.rest) || value.rest.method !== "POST" || value.rest.scope !== "discovery:read" ||
        value.rest.choices !== "/api/v1/discovery/choices" || value.rest.search !== "/api/v1/discovery/search" ||
        ("instructions" in value && typeof value.instructions !== "string") ||
        ("mcp" in value && typeof value.mcp !== "string")) invalid();
    return value as unknown as Bootstrap;
  }

  protected async readChoices(): Promise<Choices> {
    const index = await this.readIndex();
    const url = new URL(index.rest.choices, this.#url);
    const value = await this.#post("{}", { Accept: "application/json" }, url.href);
    const labels = (v: unknown) => object(v) && Object.values(v).every(label => typeof label === "string");
    if (!object(value) || typeof value.composition !== "string" || !/^[a-f0-9]{64}$/.test(value.composition) ||
        typeof value.snapshot !== "string" || !value.snapshot || typeof value.maxResults !== "number" ||
        !Number.isInteger(value.maxResults) || value.maxResults < 1 || value.maxResults > 10 ||
        !labels(value.inputs) || !labels(value.outputs)) invalid();
    return value as unknown as Choices;
  }

  protected async call(tool: string, input: unknown): Promise<unknown> {
    if (!this.#mcp) return this.#post(JSON.stringify(input), { Accept: "application/json" });
    const id = crypto.randomUUID();
    const meta = {
      "io.modelcontextprotocol/protocolVersion": protocol,
      "io.modelcontextprotocol/clientInfo": { name: "karabakom-consumer", version: "0.1.0-dev.1" },
      "io.modelcontextprotocol/clientCapabilities": {}
    };
    const envelope = await this.#post(JSON.stringify({
      jsonrpc: "2.0", id, method: "tools/call", params: { name: tool, arguments: input, _meta: meta }
    }), {
      Accept: "application/json, text/event-stream", "Mcp-Method": "tools/call",
      "Mcp-Name": tool, "MCP-Protocol-Version": protocol
    });
    if (!object(envelope) || envelope.id !== id || envelope.jsonrpc !== "2.0") invalid();
    if ("error" in envelope) throw new KarabakomError("RPC_ERROR", 200);
    const result = envelope.result;
    if (!object(result)) invalid();
    if (result.isError === true) {
      const first: unknown = Array.isArray(result.content) ? result.content[0] : undefined;
      throw new KarabakomError(code(object(first) ? first.text : undefined, "TOOL_ERROR"), 200);
    }
    if ("isError" in result && result.isError !== false) invalid();
    return result.structuredContent;
  }

  /** Return ordered, permission-filtered groups without contacting a provider. */
  async search(query: Search): Promise<SearchResult> {
    if (!matches(query, "Search")) throw new TypeError("Invalid search");
    const composition = query.composition;
    const value = await this.call("semantic_search", query);
    if (!matches(value, "Response") || !object(value) || value.composition !== composition) invalid();
    return value as unknown as SearchResult;
  }
}

export interface Bootstrap {
  version: "1";
  authentication: string;
  rest: { method: "POST"; scope: string; choices: string; search: string };
  instructions?: string;
  mcp?: string;
}

export interface Choices {
  composition: string;
  snapshot: string;
  maxResults: number;
  inputs: Record<string, string>;
  outputs: Record<string, string>;
}

/** Installation-audience REST search. Supply an HTTPS origin without a path. */
export class RestClient extends Transport {
  constructor(origin: string, options: Options) { super(origin, options, false); }
  bootstrap(): Promise<Bootstrap> { return this.readIndex(); }
  choices(): Promise<Choices> { return this.readChoices(); }
}

/** Supply the exact configured MCP resource and a token for that audience. */
export class Client extends Transport {
  constructor(resource: string, options: Options) { super(resource, options, true); }

  async describe(input: DetailInput): Promise<DetailOutput> {
    if (!matches(input, "DetailInput")) throw new TypeError("Invalid description request");
    const { kind, iri } = input;
    const value = await this.call("semantic_describe", input);
    if (!matches(value, "DetailOutput") || !object(value) || value.kind !== kind || value.iri !== iri) invalid();
    return value as unknown as DetailOutput;
  }

  async concepts(input: ConceptInput): Promise<ConceptOutput> {
    if (!matches(input, "ConceptInput")) throw new TypeError("Invalid concept request");
    const value = await this.call("semantic_concepts", input);
    if (!matches(value, "ConceptOutput")) invalid();
    return value as ConceptOutput;
  }
}
