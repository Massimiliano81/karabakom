// SPDX-License-Identifier: Apache-2.0
import { Client, KarabakomError, type Search } from "@karabakom/consumer";

export async function searchServices(resource: string, token: () => Promise<string>,
                                     composition: string, capability: string) {
  const client = new Client(resource, { token, timeoutMs: 10000 });
  const request: Search = { composition, capability };
  try {
    const results = await client.search(request);
    for (const match of results.compatible) {
      const detail = await client.describe({ kind: "CONTRACT", iri: match.contract });
      if (detail.snapshot !== results.snapshot || detail.composition !== results.composition)
        throw new Error("Catalog changed. Search again.");
      console.log(match.offering, detail.parameters);
    }
    console.log("Conditional", results.conditional.length, "Rejected", results.rejected.length,
                "Truncated", results.truncated);
  } catch (error) {
    if (error instanceof KarabakomError) console.error(error.status, error.code);
    throw error;
  }
}

// Use the hosting application's secret manager in production.
declare const process: { env: Record<string, string | undefined> };
function setting(key: string): string {
  const value = process.env[key];
  if (!value) throw new Error("Missing " + key);
  return value;
}

await searchServices(setting("KB_MCP_URL"), async () => setting("KB_TOKEN"),
                     setting("KB_COMPOSITION"), setting("KB_CAPABILITY"));
