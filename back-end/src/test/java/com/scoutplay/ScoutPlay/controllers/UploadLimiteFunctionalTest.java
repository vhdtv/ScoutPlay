package com.scoutplay.ScoutPlay.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * T25: upload acima do limite responde 413 PAYLOAD_TOO_LARGE em ApiResponse (antes era 500).
 *
 * Usa servidor real (RANDOM_PORT) porque o MockMvc não passa pelo parser de multipart,
 * que é quem aplica o limite. O limite cai para 1KB só aqui, para o teste não enviar 10MB.
 * Banco H2 próprio para não recriar o schema usado pelos outros testes.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
        "spring.servlet.multipart.max-file-size=1KB",
        "spring.servlet.multipart.max-request-size=1KB",
        "spring.datasource.url=jdbc:h2:mem:scoutplay_upload;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE;MODE=PostgreSQL"
    })
@ActiveProfiles("test")
class UploadLimiteFunctionalTest {

    @Autowired
    private TestRestTemplate http;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private JavaMailSender mailSender;

    private String cookieLogin;

    @BeforeEach
    void cadastrarAtleta() {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        String cpf = (String.valueOf(System.nanoTime()) + "00000000000").substring(0, 11);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        String corpo = """
            {"nome":"Teste","sobrenome":"Upload","email":"upload.%s@scoutplay.test","senha":"Senha123!",
             "dataNascimento":"2000-01-01","tipoConta":"ATLETA","cpf":"%s"}
            """.formatted(sufixo, cpf);

        ResponseEntity<String> resposta = http.postForEntity("/api/signup", new HttpEntity<>(corpo, headers), String.class);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        cookieLogin = resposta.getHeaders().get(HttpHeaders.SET_COOKIE).stream()
            .filter(c -> c.startsWith("access_token="))
            .map(c -> c.split(";")[0])
            .findFirst().orElseThrow();
    }

    @Test
    void avatarAcimaDoLimiteResponde413ComMensagem() throws Exception {
        ResponseEntity<String> resposta = enviar("/api/user/avatar", arquivoDe(5 * 1024), null);

        assertPayloadTooLarge(resposta);
    }

    @Test
    void postAcimaDoLimiteResponde413ComMensagem() throws Exception {
        ResponseEntity<String> resposta = enviar("/api/post/", arquivoDe(5 * 1024), "Gol");

        assertPayloadTooLarge(resposta);
    }

    private ResponseEntity<String> enviar(String rota, ByteArrayResource arquivo, String titulo) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("arquivo", arquivo);
        if (titulo != null) {
            form.add("titulo", titulo);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.add(HttpHeaders.COOKIE, cookieLogin);
        return http.postForEntity(rota, new HttpEntity<>(form, headers), String.class);
    }

    private static ByteArrayResource arquivoDe(int bytes) {
        return new ByteArrayResource(new byte[bytes]) {
            @Override
            public String getFilename() {
                return "grande.png";
            }
        };
    }

    private void assertPayloadTooLarge(ResponseEntity<String> resposta) throws Exception {
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        JsonNode json = objectMapper.readTree(resposta.getBody());
        assertThat(json.path("success").asBoolean()).isFalse();
        assertThat(json.path("errorCode").asText()).isEqualTo("PAYLOAD_TOO_LARGE");
        assertThat(json.path("message").asText()).isEqualTo("Arquivo maior que o limite de 1KB.");
    }
}
