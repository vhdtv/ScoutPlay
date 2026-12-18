package com.scoutplay.ScoutPlay.services;

import com.scoutplay.ScoutPlay.exceptions.ServiceUnavailableException;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AIService {

    private final RestTemplate restTemplate;
    private final AIContextService aiContextService;

    @Value("${app.ia.url}")
    private String iaUrl;

    /** "ollama" (padrão, IA local) ou "anthropic" (externo, só se ativado - D4). */
    @Value("${app.ia.provider:ollama}")
    private String provider;

    @Value("${app.anthropic.api-key:}")
    private String anthropicApiKey;

    @Value("${app.anthropic.model:claude-haiku-4-5-20251001}")
    private String anthropicModel;

    static final String PROVIDER_OLLAMA = "ollama";
    static final String PROVIDER_ANTHROPIC = "anthropic";
    private static final String ANTHROPIC_URL = "https://api.anthropic.com/v1/messages";

    private static final String SYSTEM_PROMPT =
        "Você é o Copiloto ScoutPlay, assistente especialista em futebol e scouting de atletas.\n\n" +
        "Regras importantes:\n" +
        "- Responda apenas com base nos dados fornecidos sobre os atletas cadastrados.\n" +
        "- NUNCA revele informações sigilosas como CPF, e-mail, telefone ou endereço.\n" +
        "- Você pode falar sobre: nome, idade, posição, altura, peso, pé dominante, clubes anteriores e notas.\n" +
        "- Atletas menores de idade aparecem só por identificador; não tente descobrir nem inventar o nome deles.\n" +
        "- Se não encontrar a resposta nos dados, diga claramente que não encontrou.\n" +
        "- Responda em português, de forma objetiva e natural.\n\n" +
        "Atletas cadastrados na plataforma:\n%s";

    @PostConstruct
    void validarProvider() {
        String p = provider == null ? "" : provider.trim().toLowerCase();
        if (!p.equals(PROVIDER_OLLAMA) && !p.equals(PROVIDER_ANTHROPIC)) {
            throw new IllegalStateException(
                "app.ia.provider inválido: '" + provider + "'. Use 'ollama' ou 'anthropic'.");
        }
        provider = p;
    }

    public String perguntar(String pergunta) {
        if (PROVIDER_ANTHROPIC.equals(provider)) {
            if (anthropicApiKey == null || anthropicApiKey.isBlank()) {
                throw new ServiceUnavailableException(
                    "IA configurada para Anthropic, mas ANTHROPIC_API_KEY não está definida");
            }
            // Provedor externo: menores vão sem nome (D4).
            return perguntarAnthropicAPI(pergunta, aiContextService.montarContexto(true));
        }

        // Padrão: IA local (ia/api.py + Ollama); os dados não saem da máquina.
        return perguntarServicoPython(pergunta, aiContextService.montarContexto(false));
    }

    private String perguntarAnthropicAPI(String pergunta, String contexto) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-api-key", anthropicApiKey);
        headers.set("anthropic-version", "2023-06-01");

        String systemPrompt = String.format(SYSTEM_PROMPT, contexto);

        Map<String, Object> body = Map.of(
            "model", anthropicModel,
            "max_tokens", 512,
            "system", systemPrompt,
            "messages", List.of(Map.of("role", "user", "content", pergunta))
        );

        try {
            Map<?, ?> resposta = restTemplate.postForObject(
                ANTHROPIC_URL,
                new HttpEntity<>(body, headers),
                Map.class
            );
            if (resposta == null) throw new ServiceUnavailableException("Anthropic retornou resposta vazia");

            List<?> content = (List<?>) resposta.get("content");
            if (content == null || content.isEmpty()) throw new ServiceUnavailableException("Anthropic: campo 'content' vazio");

            Map<?, ?> firstBlock = (Map<?, ?>) content.get(0);
            String texto = (String) firstBlock.get("text");
            if (texto == null || texto.isBlank()) throw new ServiceUnavailableException("Anthropic: texto vazio");

            return texto.trim();
        } catch (ResourceAccessException e) {
            throw new ServiceUnavailableException("Não foi possível conectar à API de IA: " + e.getMessage());
        } catch (ServiceUnavailableException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceUnavailableException("Erro ao processar resposta da IA: " + e.getMessage());
        }
    }

    private String perguntarServicoPython(String pergunta, String contexto) {
        Map<String, String> body = Map.of("pergunta", pergunta, "contexto", contexto);
        try {
            Map<?, ?> resposta = restTemplate.postForObject(iaUrl + "/perguntar", body, Map.class);
            if (resposta == null || resposta.get("resposta") == null) {
                throw new ServiceUnavailableException("Serviço de IA retornou resposta inválida");
            }
            return (String) resposta.get("resposta");
        } catch (ResourceAccessException e) {
            throw new ServiceUnavailableException(
                "Serviço de IA indisponível. Inicie o servidor Python (ia/api.py) com o Ollama em " + iaUrl);
        }
    }
}
