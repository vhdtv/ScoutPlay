package com.scoutplay.ScoutPlay.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de permissão de ponta a ponta (T14): quem pode fazer o quê com o usuário real
 * logado por cookie. Cada teste cria os próprios usuários para não depender de ordem.
 * 401 = sem login; 403 = logado mas sem o tipo de conta ou sem ser dono do recurso.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AutorizacaoFunctionalTest {

    private static final AtomicInteger CONTADOR_IP = new AtomicInteger(100);
    private static final String AVALIACAO = "{\"nota\":7,\"comentario\":\"bom passe\"}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private JavaMailSender mailSender;

    // ── Login ────────────────────────────────────────────────────────────────

    @Test
    void loginComSenhaErradaOuEmailInexistenteFalhaComAMesmaMensagemESemCookie() throws Exception {
        Usuario atleta = cadastrar("ATLETA", "2000-01-01");

        mvc.perform(post("/api/login").with(ipDistinto())
                .contentType(MediaType.APPLICATION_JSON)
                .content(login(atleta.email, "SenhaErrada1!")))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"))
            .andExpect(jsonPath("$.message").value("Email ou senha inválidos"))
            .andExpect(cookie().doesNotExist("access_token"));

        // e-mail inexistente devolve a mesma mensagem, para não revelar quem tem conta
        mvc.perform(post("/api/login").with(ipDistinto())
                .contentType(MediaType.APPLICATION_JSON)
                .content(login("ninguem." + UUID.randomUUID() + "@scoutplay.test", "Senha123!")))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"))
            .andExpect(jsonPath("$.message").value("Email ou senha inválidos"))
            .andExpect(cookie().doesNotExist("access_token"));
    }

    @Test
    void loginAceitaEmailComMaiusculasEOCookieDevolvidoAbreASessao() throws Exception {
        Usuario atleta = cadastrar("ATLETA", "2000-01-01");

        Cookie cookieLogin = mvc.perform(post("/api/login").with(ipDistinto())
                .contentType(MediaType.APPLICATION_JSON)
                .content(login(atleta.email.toUpperCase(), "Senha123!")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.username").value(atleta.username))
            .andReturn().getResponse().getCookie("access_token");

        mvc.perform(get("/api/session").cookie(cookieLogin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.username").value(atleta.username));
    }

    @Test
    void tokenInvalidoOuAdulteradoNaoAbreSessao() throws Exception {
        Usuario atleta = cadastrar("ATLETA", "2000-01-01");
        String adulterado = atleta.cookie.getValue() + "x";

        mvc.perform(get("/api/session").cookie(new Cookie("access_token", "nao-e-um-jwt")))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/session").cookie(new Cookie("access_token", adulterado)))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/session").header("Authorization", "Bearer " + adulterado))
            .andExpect(status().isUnauthorized());
    }

    // ── Avaliar (só olheiro) ─────────────────────────────────────────────────

    @Test
    void somenteOlheiroLogadoAvalia() throws Exception {
        Usuario alvo = cadastrar("ATLETA", "2003-03-03");
        Usuario responsavel = cadastrar("RESPONSAVEL", "1980-01-01");
        Usuario olheiro = cadastrar("OLHEIRO", "1985-01-01");

        mvc.perform(post("/api/user/{u}/avaliar", alvo.username)
                .contentType(MediaType.APPLICATION_JSON).content(AVALIACAO))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/user/{u}/avaliar", alvo.username).cookie(responsavel.cookie)
                .contentType(MediaType.APPLICATION_JSON).content(AVALIACAO))
            .andExpect(status().isForbidden());

        // as recusas não gravaram nada
        mvc.perform(get("/api/user/{u}/avaliacoes", alvo.username))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(0));

        mvc.perform(post("/api/user/{u}/avaliar", alvo.username).cookie(olheiro.cookie)
                .contentType(MediaType.APPLICATION_JSON).content(AVALIACAO))
            .andExpect(status().isOk());
        mvc.perform(get("/api/user/{u}/avaliacoes", alvo.username))
            .andExpect(jsonPath("$.data.length()").value(1));
    }

    // ── Shortlist (só olheiro, cada um com a sua) ────────────────────────────

    @Test
    void shortlistESoDoOlheiroEUmOlheiroNaoVeADoOutro() throws Exception {
        Usuario alvo = cadastrar("ATLETA", "2003-03-03");
        Usuario atleta = cadastrar("ATLETA", "2001-01-01");
        Usuario olheiro = cadastrar("OLHEIRO", "1985-01-01");
        Usuario outroOlheiro = cadastrar("OLHEIRO", "1986-01-01");

        mvc.perform(post("/api/user/{u}/shortlist", alvo.username))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/user/{u}/shortlist", alvo.username).cookie(atleta.cookie))
            .andExpect(status().isForbidden());
        mvc.perform(delete("/api/user/{u}/shortlist", alvo.username).cookie(atleta.cookie))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/shortlist").cookie(atleta.cookie))
            .andExpect(status().isForbidden());

        mvc.perform(post("/api/user/{u}/shortlist", alvo.username).cookie(olheiro.cookie))
            .andExpect(status().isOk());
        mvc.perform(get("/api/shortlist").cookie(olheiro.cookie))
            .andExpect(jsonPath("$.data.length()").value(1));
        mvc.perform(get("/api/shortlist").cookie(outroOlheiro.cookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(0));

        mvc.perform(delete("/api/user/{u}/shortlist", alvo.username).cookie(olheiro.cookie))
            .andExpect(status().isOk());
        mvc.perform(get("/api/shortlist").cookie(olheiro.cookie))
            .andExpect(jsonPath("$.data.length()").value(0));
    }

    // ── Regras de avaliação e lista (T18 / D6) ───────────────────────────────

    @Test
    void olheiroNaoAvaliaNemListaOlheiroOuASiMesmo() throws Exception {
        Usuario olheiro = cadastrar("OLHEIRO", "1985-01-01");
        Usuario outroOlheiro = cadastrar("OLHEIRO", "1986-01-01");

        for (Usuario alvo : new Usuario[] { outroOlheiro, olheiro }) {
            mvc.perform(post("/api/user/{u}/avaliar", alvo.username).cookie(olheiro.cookie)
                    .contentType(MediaType.APPLICATION_JSON).content(AVALIACAO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
            mvc.perform(post("/api/user/{u}/shortlist", alvo.username).cookie(olheiro.cookie))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));
            mvc.perform(get("/api/user/{u}/avaliacoes", alvo.username))
                .andExpect(jsonPath("$.data.length()").value(0));
        }
        mvc.perform(get("/api/shortlist").cookie(olheiro.cookie))
            .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void segundaAvaliacaoDoMesmoOlheiroAtualizaAPrimeira() throws Exception {
        Usuario atleta = cadastrar("ATLETA", "2003-03-03");
        Usuario olheiro = cadastrar("OLHEIRO", "1985-01-01");
        Usuario outroOlheiro = cadastrar("OLHEIRO", "1986-01-01");

        String primeiraId = objectMapper.readTree(
            mvc.perform(post("/api/user/{u}/avaliar", atleta.username).cookie(olheiro.cookie)
                    .contentType(MediaType.APPLICATION_JSON).content(AVALIACAO))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString())
            .path("data").path("id").asText();

        mvc.perform(post("/api/user/{u}/avaliar", atleta.username).cookie(olheiro.cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nota\":9,\"comentario\":\"evoluiu no passe\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.id").value(primeiraId))
            .andExpect(jsonPath("$.data.nota").value(9));

        mvc.perform(get("/api/user/{u}/avaliacoes", atleta.username))
            .andExpect(jsonPath("$.data.length()").value(1))
            .andExpect(jsonPath("$.data[0].nota").value(9))
            .andExpect(jsonPath("$.data[0].comentario").value("evoluiu no passe"));

        // outro olheiro continua tendo a sua própria avaliação
        mvc.perform(post("/api/user/{u}/avaliar", atleta.username).cookie(outroOlheiro.cookie)
                .contentType(MediaType.APPLICATION_JSON).content(AVALIACAO))
            .andExpect(status().isOk());
        mvc.perform(get("/api/user/{u}/avaliacoes", atleta.username))
            .andExpect(jsonPath("$.data.length()").value(2));
    }

    @Test
    void listaGuardaAtletaUmaVezMesmoComMaiusculas() throws Exception {
        Usuario atleta = cadastrar("ATLETA", "2003-03-03");
        Usuario olheiro = cadastrar("OLHEIRO", "1985-01-01");

        mvc.perform(post("/api/user/{u}/shortlist", atleta.username).cookie(olheiro.cookie))
            .andExpect(status().isOk());
        mvc.perform(post("/api/user/{u}/shortlist", atleta.username.toUpperCase()).cookie(olheiro.cookie))
            .andExpect(status().isOk());
        mvc.perform(get("/api/shortlist").cookie(olheiro.cookie))
            .andExpect(jsonPath("$.data.length()").value(1))
            .andExpect(jsonPath("$.data[0].username").value(atleta.username));

        mvc.perform(post("/api/user/{u}/shortlist", "nao-existe-" + UUID.randomUUID()).cookie(olheiro.cookie))
            .andExpect(status().isNotFound());
    }

    // ── Posts de outro usuário ───────────────────────────────────────────────

    @Test
    void somenteOAutorApagaOProprioPost() throws Exception {
        Usuario autor = cadastrar("ATLETA", "2000-02-02");
        Usuario outro = cadastrar("ATLETA", "2000-03-03");
        Usuario olheiro = cadastrar("OLHEIRO", "1985-01-01");

        MvcResult criado = mvc.perform(multipart("/api/post/")
                .file(new MockMultipartFile("arquivo", "lance.png", "image/png",
                    new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10}))
                .param("titulo", "Lance")
                .param("descricao", "Gol de falta")
                .cookie(autor.cookie))
            .andExpect(status().isOk())
            .andReturn();
        var post = objectMapper.readTree(criado.getResponse().getContentAsString()).path("data");
        String postId = post.path("url").asText();
        String arquivo = post.path("src").asText();

        try {
            mvc.perform(delete("/api/post/{id}", postId))
                .andExpect(status().isUnauthorized());
            mvc.perform(delete("/api/post/{id}", postId).cookie(outro.cookie))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false));
            mvc.perform(delete("/api/post/{id}", postId).cookie(olheiro.cookie))
                .andExpect(status().isForbidden());

            // as tentativas negadas não apagaram o post
            mvc.perform(get("/api/post/{id}", postId))
                .andExpect(status().isOk());

            mvc.perform(delete("/api/post/{id}", postId).cookie(autor.cookie))
                .andExpect(status().isOk());
            mvc.perform(get("/api/post/{id}", postId))
                .andExpect(status().isNotFound());
        } finally {
            if (!arquivo.isBlank()) Files.deleteIfExists(Path.of("uploads/media").resolve(arquivo));
        }
    }

    // ── Vínculo responsável ↔ atleta (D3) ────────────────────────────────────

    /** T26: a busca já traz a situação do convite para o responsável, sem 1 requisição por card. */
    @Test
    void buscaDeAtletasTrazSituacaoDoConviteSoParaResponsavel() throws Exception {
        // nome único (só letras) para a busca achar exatamente este atleta
        String nome = "Busca" + UUID.randomUUID().toString().replaceAll("[^a-f]", "");
        Usuario menor = cadastrar("ATLETA", "2012-01-01", nome);
        Usuario responsavel = cadastrar("RESPONSAVEL", "1980-01-01");
        Usuario olheiro = cadastrar("OLHEIRO", "1985-01-01");

        mvc.perform(get("/api/atletas").param("nome", nome).cookie(responsavel.cookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(1))
            .andExpect(jsonPath("$.data[0].username").value(menor.username))
            .andExpect(jsonPath("$.data[0].situacaoConvite").value("NENHUM"));

        mvc.perform(post("/api/user/{u}/responsavel", menor.username).cookie(responsavel.cookie))
            .andExpect(status().isOk());
        mvc.perform(get("/api/atletas").param("nome", nome).cookie(responsavel.cookie))
            .andExpect(jsonPath("$.data[0].situacaoConvite").value("PENDENTE"));

        mvc.perform(post("/api/convites-responsavel/{r}/aceitar", responsavel.username).cookie(menor.cookie))
            .andExpect(status().isOk());
        mvc.perform(get("/api/atletas").param("nome", nome).cookie(responsavel.cookie))
            .andExpect(jsonPath("$.data[0].situacaoConvite").value("ACEITO"));

        // olheiro e visitante anônimo não recebem o campo
        mvc.perform(get("/api/atletas").param("nome", nome).cookie(olheiro.cookie))
            .andExpect(jsonPath("$.data[0].username").value(menor.username))
            .andExpect(jsonPath("$.data[0].situacaoConvite").doesNotExist());
        mvc.perform(get("/api/atletas").param("nome", nome))
            .andExpect(jsonPath("$.data[0].username").value(menor.username))
            .andExpect(jsonPath("$.data[0].situacaoConvite").doesNotExist());
    }

    @Test
    void cadaPassoDoVinculoExigeOTipoDeContaCerto() throws Exception {
        Usuario menor = cadastrar("ATLETA", "2012-01-01");
        Usuario responsavel = cadastrar("RESPONSAVEL", "1980-01-01");
        Usuario olheiro = cadastrar("OLHEIRO", "1985-01-01");

        // só responsável convida
        mvc.perform(post("/api/user/{u}/responsavel", menor.username))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/user/{u}/responsavel", menor.username).cookie(olheiro.cookie))
            .andExpect(status().isForbidden());

        mvc.perform(post("/api/user/{u}/responsavel", menor.username).cookie(responsavel.cookie))
            .andExpect(status().isOk());

        // só atleta lista e responde convites; o próprio responsável não aceita por ele
        mvc.perform(get("/api/convites-responsavel").cookie(olheiro.cookie))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/convites-responsavel/{r}/aceitar", responsavel.username)
                .cookie(responsavel.cookie))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/convites-responsavel/{r}/aceitar", responsavel.username)
                .cookie(olheiro.cookie))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/user").param("user", menor.username))
            .andExpect(jsonPath("$.data.detalhesPerfil.possuiResponsavel").value(false));

        mvc.perform(post("/api/convites-responsavel/{r}/aceitar", responsavel.username)
                .cookie(menor.cookie))
            .andExpect(status().isOk());

        // só o responsável desfaz o vínculo; olheiro e o próprio atleta não
        mvc.perform(delete("/api/user/{u}/responsavel", menor.username).cookie(olheiro.cookie))
            .andExpect(status().isForbidden());
        mvc.perform(delete("/api/user/{u}/responsavel", menor.username).cookie(menor.cookie))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/user").param("user", menor.username))
            .andExpect(jsonPath("$.data.detalhesPerfil.possuiResponsavel").value(true));
    }

    // ── Códigos de erro (T19): nada disso pode virar 500 ─────────────────────

    @Test
    void comentarioDeAvaliacaoAcimaDe500CaracteresDa400() throws Exception {
        Usuario atleta = cadastrar("ATLETA", "2003-03-03");
        Usuario olheiro = cadastrar("OLHEIRO", "1985-01-01");

        mvc.perform(post("/api/user/{u}/avaliar", atleta.username).cookie(olheiro.cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nota\":7,\"comentario\":\"" + "a".repeat(501) + "\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.data.comentario").exists());

        // 500 caracteres cabe na coluna
        mvc.perform(post("/api/user/{u}/avaliar", atleta.username).cookie(olheiro.cookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nota\":7,\"comentario\":\"" + "a".repeat(500) + "\"}"))
            .andExpect(status().isOk());
    }

    @Test
    void rotaInexistenteDa404EMetodoErradoDa405() throws Exception {
        Usuario atleta = cadastrar("ATLETA", "2003-03-03");

        mvc.perform(get("/api/inexistente").cookie(atleta.cookie))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));

        mvc.perform(put("/api/login").cookie(atleta.cookie)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(header().string("Allow", "POST"))
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.errorCode").value("METHOD_NOT_ALLOWED"));

        // sem login, rota fora do permitAll continua 401 (o filtro de segurança responde antes)
        mvc.perform(get("/api/inexistente"))
            .andExpect(status().isUnauthorized());
    }

    // ── Apoio ────────────────────────────────────────────────────────────────

    private record Usuario(String email, String username, Cookie cookie) {}

    private Usuario cadastrar(String tipo, String nascimento) throws Exception {
        return cadastrar(tipo, nascimento, "Teste");
    }

    private Usuario cadastrar(String tipo, String nascimento, String nome) throws Exception {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        String email = tipo.toLowerCase() + "." + sufixo + "@scoutplay.test";
        String cpf = (String.valueOf(System.nanoTime()) + "00000000000").substring(0, 11);
        MvcResult resultado = mvc.perform(post("/api/signup").with(ipDistinto())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"nome":"%s","sobrenome":"Permissao","email":"%s","senha":"Senha123!",
                     "dataNascimento":"%s","tipoConta":"%s","cpf":"%s"}
                    """.formatted(nome, email, nascimento, tipo, cpf)))
            .andExpect(status().isOk())
            .andReturn();
        String username = objectMapper.readTree(resultado.getResponse().getContentAsString())
            .path("data").path("username").asText();
        return new Usuario(email, username, resultado.getResponse().getCookie("access_token"));
    }

    private String login(String email, String senha) throws Exception {
        return objectMapper.writeValueAsString(java.util.Map.of("email", email, "senha", senha));
    }

    /** IP diferente por requisição de login/cadastro para não esbarrar no limite do RateLimitFilter. */
    private static RequestPostProcessor ipDistinto() {
        int n = CONTADOR_IP.incrementAndGet();
        return request -> {
            request.setRemoteAddr("10.1." + (n / 250) + "." + (n % 250 + 1));
            return request;
        };
    }
}
