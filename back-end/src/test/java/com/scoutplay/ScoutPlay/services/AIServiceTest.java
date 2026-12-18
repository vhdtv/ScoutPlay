package com.scoutplay.ScoutPlay.services;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import com.scoutplay.ScoutPlay.exceptions.ServiceUnavailableException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AIService - escolha do provedor de IA")
class AIServiceTest {

    @InjectMocks
    private AIService aiService;

    @Mock private RestTemplate restTemplate;
    @Mock private AIContextService aiContextService;

    private void configurar(String provider, String apiKey) {
        ReflectionTestUtils.setField(aiService, "provider", provider);
        ReflectionTestUtils.setField(aiService, "anthropicApiKey", apiKey);
        ReflectionTestUtils.setField(aiService, "anthropicModel", "modelo-teste");
        ReflectionTestUtils.setField(aiService, "iaUrl", "http://ia-local");
        aiService.validarProvider();
    }

    @Test
    @DisplayName("padrão ollama usa a IA local mesmo com chave Anthropic definida")
    void ollamaIgnoraChaveAnthropic() {
        configurar("ollama", "sk-qualquer");
        when(aiContextService.montarContexto(false)).thenReturn("ctx");
        when(restTemplate.postForObject(eq("http://ia-local/perguntar"), any(), eq(Map.class)))
            .thenReturn(Map.of("resposta", "ok local"));

        assertEquals("ok local", aiService.perguntar("quem joga de zagueiro?"));
        verify(restTemplate, never()).postForObject(contains("anthropic"), any(), any());
        verify(aiContextService, never()).montarContexto(true);
    }

    @Test
    @DisplayName("anthropic usa contexto anonimizado e o modelo configurado")
    @SuppressWarnings("unchecked")
    void anthropicUsaContextoAnonimizado() {
        configurar("Anthropic", "sk-teste");
        when(aiContextService.montarContexto(true)).thenReturn("Atleta menor de idade #1, 15 anos");
        when(restTemplate.postForObject(contains("api.anthropic.com"), any(HttpEntity.class), eq(Map.class)))
            .thenReturn(Map.of("content", List.of(Map.of("text", "ok externo"))));

        assertEquals("ok externo", aiService.perguntar("pergunta"));

        ArgumentCaptor<HttpEntity<Map<String, Object>>> captor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).postForObject(contains("api.anthropic.com"), captor.capture(), eq(Map.class));
        Map<String, Object> body = captor.getValue().getBody();
        assertEquals("modelo-teste", body.get("model"));
        assertTrue(((String) body.get("system")).contains("Atleta menor de idade #1"));
        verify(aiContextService, never()).montarContexto(false);
    }

    @Test
    @DisplayName("anthropic sem chave retorna serviço indisponível")
    void anthropicSemChave() {
        configurar("anthropic", "");
        assertThrows(ServiceUnavailableException.class, () -> aiService.perguntar("pergunta"));
        verifyNoInteractions(restTemplate);
    }

    @Test
    @DisplayName("provider inválido impede a aplicação de subir")
    void providerInvalido() {
        ReflectionTestUtils.setField(aiService, "provider", "openai");
        assertThrows(IllegalStateException.class, () -> aiService.validarProvider());
    }
}
