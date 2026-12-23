// SPDX-License-Identifier: Apache-2.0
package org.karabakom.registration;

import java.net.URI;
import java.util.List;

/** Closed diagnostic protocol profiles. A preset describes input requirements, never egress authority. */
final class AiPresets {
    record Preset(String id, String label, String base, String protocol, String auth,
                  String cap, boolean discovery, boolean implemented) {}

    private static final List<Preset> ALL = List.of(
            chat("openai", "OpenAI", "https://api.openai.com/v1", true, true),
            new Preset("azure", "Azure OpenAI", "https://{resource}.openai.azure.com/openai/v1",
                    "chat", "api-key", "max_completion_tokens", false, true),
            new Preset("anthropic", "Anthropic", "https://api.anthropic.com/v1",
                    "messages", "x-api-key", "max_tokens", false, true),
            new Preset("gemini", "Google Gemini", "https://generativelanguage.googleapis.com/v1beta",
                    "generateContent", "x-goog-api-key", "maxOutputTokens", false, true),
            new Preset("bedrock", "AWS Bedrock", "https://bedrock-runtime.{region}.amazonaws.com",
                    "converse", "sigv4", "maxTokens", false, false),
            chat("mistral", "Mistral AI", "https://api.mistral.ai/v1", false, false),
            chat("groq", "Groq", "https://api.groq.com/openai/v1", false, true),
            chat("deepseek", "DeepSeek", "https://api.deepseek.com", false, false),
            new Preset("ollama", "Ollama", "https://{host}/api", "ollama", "bearer", "num_predict", false, true),
            chat("vllm", "vLLM", "https://{host}/v1", true, false),
            chat("lmstudio", "LM Studio", "https://{host}/v1", true, false),
            new Preset("custom", "Custom", "", "chat", "grant", "grant", true, true));

    private static Preset chat(String id, String name, String base, boolean discovery, boolean completion) {
        return new Preset(id, name, base, "chat", "bearer",
                completion ? "max_completion_tokens" : "max_tokens", discovery, true);
    }

    static List<Preset> all() { return ALL; }

    static Preset get(String id) {
        return ALL.stream().filter(p -> p.id.equals(id)).findFirst().orElseThrow(IllegalArgumentException::new);
    }

    static List<String> zones(String id) {
        return switch (get(id).id()) {
            case "custom" -> List.of("public", "private", "local");
            case "ollama", "vllm", "lmstudio" -> List.of("private", "local");
            default -> List.of("public");
        };
    }

    static boolean modelId(String id) {
        return id != null && id.matches("[A-Za-z0-9][A-Za-z0-9_.:/-]{0,127}") && !id.contains("..");
    }

    static void validate(String preset, String endpoint, String model, String zone) {
        Preset p = get(preset);
        if (endpoint == null || endpoint.length() > 512 || !modelId(model)
                || !zones(preset).contains(zone)) throw new IllegalArgumentException();
        URI uri = URI.create(endpoint);
        String host = uri.getHost();
        boolean http = endpoint.startsWith("http://");
        boolean loopback = http && zone.equals("local") && ("localhost".equals(host) || "127.0.0.1".equals(host));
        if (http && (zone.equals("public") || uri.getPort() > 0 && uri.getPort() < 1024 && uri.getPort() != 80))
            throw new IllegalArgumentException();
        if (host == null || host.length() > 253 || !loopback && !host.matches("([a-z0-9-]+[.])+[a-z]{2,63}")
                || host.contains("metadata") || host.endsWith(".localhost")
                || uri.getPort() == 0 || uri.getPort() > 65535
                || !uri.getRawPath().matches("(/[A-Za-z0-9_-]+)*")
                || !endpoint.equals((http ? "http://" : "https://") + host + (uri.getPort() < 0 ? "" : ":" + uri.getPort()) + uri.getRawPath()))
            throw new IllegalArgumentException();
        boolean allowed = switch (preset) {
            case "custom" -> true;
            case "ollama", "vllm", "lmstudio" -> !zone.equals("public")
                    && uri.getRawPath().equals(preset.equals("ollama") ? "/api" : "/v1");
            case "azure" -> zone.equals("public")
                    && endpoint.matches("https://[a-z0-9-]+[.]openai[.]azure[.]com/openai/v1");
            case "bedrock" -> zone.equals("public")
                    && endpoint.matches("https://bedrock-runtime[.][a-z0-9-]+[.]amazonaws[.]com");
            default -> zone.equals("public") && p.base.equals(endpoint);
        };
        if (!allowed || (preset.equals("gemini") && !model.matches("[a-zA-Z0-9_.-]+")))
            throw new IllegalArgumentException();
    }

    private AiPresets() {}
}
