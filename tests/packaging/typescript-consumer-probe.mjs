// SPDX-License-Identifier: Apache-2.0
import { Client, RestClient, KarabakomError } from "@karabakom/consumer";
import { readFileSync } from "node:fs";

const { url, token, rest, operation, input } = JSON.parse(readFileSync(0, "utf8"));
const client = new (rest ? RestClient : Client)(url, { token });
try {
  const result = await client[operation](input);
  console.log(JSON.stringify(result));
} catch (error) {
  if (!(error instanceof KarabakomError)) throw error;
  console.log(JSON.stringify({ error: error.code, status: error.status }));
}
