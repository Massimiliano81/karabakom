// SPDX-License-Identifier: Apache-2.0
package org.karabakom.integration;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;

/** Serial adapter cost and repeatability for distinct synthetic documents.
 * Excludes acquisition, listener startup, persistence, AI and publication. */
class AdapterBurst {
    private static final String DISCOVER = """
        {"jsonrpc":"2.0","id":1,"result":{"supportedVersions":["2026-07-28"],
        "capabilities":{"tools":{}},"ttlMs":0,"cacheScope":"private","resultType":"complete"}}
        """;
    private static final String PAGE = """
        {"jsonrpc":"2.0","id":1,"result":{"tools":[{"name":"reportScrap%d",
        "description":"Units discarded after final inspection.",
        "inputSchema":{"type":"object","properties":{"batchId":{"type":"string"}}},
        "outputSchema":{"type":"object","properties":{"scrapQty":{"type":"number"}}}}],
        "ttlMs":0,"cacheScope":"private"}}
        """;
    private static final String API = """
        {"openapi":"3.1.1","info":{"title":"Inspection","version":"1"},"paths":{"/reports/%d":{"get":{
        "summary":"Report rejected quantity","responses":{"200":{"description":"Inspection result",
        "content":{"application/json":{"schema":{"type":"object","properties":{"inspection":{
        "type":"object","properties":{"scrapQty":{"type":"number"}}}}}}}}}}}}}
        """;
    private static final String CARD = """
        {"name":"Line %d","description":"Production","version":"1.0",
        "supportedInterfaces":[{"url":"https://agent.example/a2a","protocolBinding":"JSONRPC",
        "protocolVersion":"1.0"}],"capabilities":{},"defaultInputModes":["text/plain"],
        "defaultOutputModes":["text/plain"],"skills":[{"id":"report%d","name":"Report rejected quantity",
        "description":"Units discarded after final inspection.","tags":["inspection"]}]}
        """;

    private static String normalize(String origin, int id) {
        return switch (origin) {
            case "REST" -> new OpenApiAdapter().normalize(
                    new IntegrationAdapter.Format("openapi","application/json","3.1.1"),
                    API.formatted(id)).candidate().contractJson();
            case "MCP" -> new McpCatalogAdapter().normalize(McpCatalogAdapter.FORMAT,"discover",
                    Map.of("discover",DISCOVER,"page0",PAGE.formatted(id))).candidate().contractJson();
            case "A2A" -> new A2aCardAdapter().normalize(A2aCardAdapter.FORMAT,
                    CARD.formatted(id,id)).candidate().contractJson();
            default -> throw new IllegalArgumentException(origin);
        };
    }

    static void main() {
        var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        System.out.println("origin,n,pass,ms,cpuMs,bytes");
        for (String origin : new String[]{"REST","MCP","A2A"}) {
            for (int n : new int[]{1,10,100,1000}) {
                var first = new ArrayList<String>();
                for (int pass = 0; pass < 2; pass++) {
                    long start = System.nanoTime(), cpu = bean.getCurrentThreadCpuTime();
                    long bytes = bean.getCurrentThreadAllocatedBytes();
                    for (int i = 0; i < n; i++) {
                        String json = normalize(origin,i);
                        if (pass == 0) first.add(json);
                        else if (!first.get(i).equals(json)) throw new IllegalStateException("drift");
                    }
                    System.out.printf(Locale.ROOT,"%s,%d,%d,%.3f,%.3f,%d%n",origin,n,pass,
                            (System.nanoTime()-start)/1e6,(bean.getCurrentThreadCpuTime()-cpu)/1e6,
                            bean.getCurrentThreadAllocatedBytes()-bytes);
                    if (first.stream().distinct().count()!=n) throw new IllegalStateException("duplicate");
                }
            }
        }
    }
}
