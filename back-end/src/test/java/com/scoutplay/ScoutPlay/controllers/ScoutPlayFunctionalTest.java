package com.scoutplay.ScoutPlay.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ScoutPlayFunctionalTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private JavaMailSender mailSender;

    @Test
    void rotasPrivadasDevemNegarUsuarioAnonimo() throws Exception {
        mvc.perform(get("/api/session"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.success").value(false));

        mvc.perform(post("/api/ia/prompt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"pergunta\":\"liste atletas\"}"))
            .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/post/"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void requisicoesMutaveisDeOrigemNaoPermitidaDevemSerBloqueadas() throws Exception {
        mvc.perform(post("/api/login")
                .header("Origin", "https://site-malicioso.example")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("email", "ninguem@example.com", "senha", "Senha123!")))
            .andExpect(status().isForbidden())
            .andExpect(content().string("Invalid CORS request"));
    }

    @Test
    void paginacaoInvalidaDeveRetornarErroDeCliente() throws Exception {
        mvc.perform(get("/api/post/").param("page", "-1").param("size", "1000"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errorCode").value("BAD_REQUEST"));
    }

    @Test
    void cadastroLoginSessaoEPerfilDevemFuncionar() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "atleta." + suffix + "@scoutplay.test";
        MvcResult cadastro = cadastrar(email, "ATLETA", "2000-01-10", "123" + digits(suffix));
        Cookie cookieAcesso = cadastro.getResponse().getCookie("access_token");
        String username = objectMapper.readTree(cadastro.getResponse().getContentAsString())
            .path("data").path("username").asText();

        mvc.perform(get("/api/session").cookie(cookieAcesso))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.username").value(username))
            .andExpect(jsonPath("$.data.roles[0]").value("ATLETA"));

        mvc.perform(get("/api/user").param("user", username).cookie(cookieAcesso))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.username").value(username))
            .andExpect(jsonPath("$.data.tipoConta[0]").value("ATLETA"));

        mvc.perform(post("/api/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("email", email, "senha", "Senha123!")))
            .andExpect(status().isOk())
            .andExpect(cookie().httpOnly("access_token", true));
    }

    @Test
    void somenteOlheiroPodeAvaliarEUsarShortlist() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        MvcResult atletaAlvo = cadastrar(
            "alvo." + suffix + "@scoutplay.test", "ATLETA", "2002-02-02", "223" + digits(suffix));
        String alvoUsername = objectMapper.readTree(atletaAlvo.getResponse().getContentAsString())
            .path("data").path("username").asText();

        Cookie atletaCookie = cadastrar(
            "ator." + suffix + "@scoutplay.test", "ATLETA", "2001-01-01", "323" + digits(suffix))
            .getResponse().getCookie("access_token");

        mvc.perform(post("/api/user/{username}/avaliar", alvoUsername)
                .cookie(atletaCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nota\":8,\"comentario\":\"boa leitura de jogo\"}"))
            .andExpect(status().isForbidden());

        Cookie olheiroCookie = cadastrar(
            "olheiro." + suffix + "@scoutplay.test", "OLHEIRO", "1985-03-03", "423" + digits(suffix))
            .getResponse().getCookie("access_token");

        mvc.perform(post("/api/user/{username}/avaliar", alvoUsername)
                .cookie(olheiroCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nota\":8,\"comentario\":\"boa leitura de jogo\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.nota").value(8));

        mvc.perform(post("/api/user/{username}/shortlist", alvoUsername).cookie(olheiroCookie))
            .andExpect(status().isOk());

        mvc.perform(get("/api/shortlist").cookie(olheiroCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[0].username").value(alvoUsername));
    }

    @Test
    void perfilInformaSeAtletaEstaNaMinhaListaDoOlheiroLogado() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        MvcResult atleta = cadastrar(
            "lista." + suffix + "@scoutplay.test", "ATLETA", "2003-03-03", "623" + digits(suffix));
        String atletaUsername = objectMapper.readTree(atleta.getResponse().getContentAsString())
            .path("data").path("username").asText();
        Cookie olheiroCookie = cadastrar(
            "olh1." + suffix + "@scoutplay.test", "OLHEIRO", "1980-01-01", "723" + digits(suffix))
            .getResponse().getCookie("access_token");
        Cookie outroOlheiroCookie = cadastrar(
            "olh2." + suffix + "@scoutplay.test", "OLHEIRO", "1981-01-01", "823" + digits(suffix))
            .getResponse().getCookie("access_token");

        // antes de adicionar: fora da lista
        mvc.perform(get("/api/user").param("user", atletaUsername).cookie(olheiroCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.naMinhaLista").value(false));

        mvc.perform(post("/api/user/{username}/shortlist", atletaUsername).cookie(olheiroCookie))
            .andExpect(status().isOk());

        // ao reabrir o perfil, o olheiro que adicionou vê o atleta na lista
        mvc.perform(get("/api/user").param("user", atletaUsername).cookie(olheiroCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.naMinhaLista").value(true));

        // outro olheiro e visitante anônimo não
        mvc.perform(get("/api/user").param("user", atletaUsername).cookie(outroOlheiroCookie))
            .andExpect(jsonPath("$.data.naMinhaLista").value(false));
        mvc.perform(get("/api/user").param("user", atletaUsername))
            .andExpect(jsonPath("$.data.naMinhaLista").value(false));

        // depois de remover, volta a false
        mvc.perform(delete("/api/user/{username}/shortlist", atletaUsername).cookie(olheiroCookie))
            .andExpect(status().isOk());
        mvc.perform(get("/api/user").param("user", atletaUsername).cookie(olheiroCookie))
            .andExpect(jsonPath("$.data.naMinhaLista").value(false));
    }

    @Test
    void atletaPodePublicarImagemEFeedPublicoPodeListaLa() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Cookie atletaCookie = cadastrar(
            "post." + suffix + "@scoutplay.test", "ATLETA", "2000-05-05", "523" + digits(suffix))
            .getResponse().getCookie("access_token");

        byte[] png = new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};
        MockMultipartFile arquivo = new MockMultipartFile("arquivo", "jogada.png", "image/png", png);
        String filename = null;
        try {
            MvcResult resultado = mvc.perform(multipart("/api/post/")
                    .file(arquivo)
                    .param("titulo", "Treino funcional")
                    .param("descricao", "Finalização e movimentação")
                    .cookie(atletaCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();

            JsonNode body = objectMapper.readTree(resultado.getResponse().getContentAsString());
            filename = body.path("data").path("src").asText();

            mvc.perform(get("/api/media/{filename}", filename))
                .andExpect(status().isOk());

            mvc.perform(get("/api/post/").param("page", "0").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
        } finally {
            if (filename != null && !filename.isBlank()) {
                Files.deleteIfExists(Path.of("uploads/media").resolve(filename));
            }
        }
    }

    @Test
    void recuperacaoDeSenhaDeveUsarTokenUnico() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "reset." + suffix + "@scoutplay.test";
        cadastrar(email, "ATLETA", "2000-06-06", "623" + digits(suffix));

        mvc.perform(post("/api/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("email", email)))
            .andExpect(status().isOk());

        org.mockito.ArgumentCaptor<SimpleMailMessage> captor =
            org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        String texto = captor.getValue().getText();
        String token = texto.substring(texto.indexOf("token=") + 6).split("\\s")[0];

        mvc.perform(post("/api/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("token", token, "novaSenha", "NovaSenha123!")))
            .andExpect(status().isOk());

        mvc.perform(post("/api/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("email", email, "senha", "NovaSenha123!")))
            .andExpect(status().isOk());

        mvc.perform(post("/api/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("token", token, "novaSenha", "OutraSenha123!")))
            .andExpect(status().isBadRequest());
    }

    @Test
    void vinculoDeResponsavelSoValeDepoisQueOAtletaAceitaOConvite() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        MvcResult menor = cadastrar(
            "menor." + suffix + "@scoutplay.test", "ATLETA", "2012-07-07", "723" + digits(suffix));
        Cookie menorCookie = menor.getResponse().getCookie("access_token");
        String menorUsername = username(menor);
        Cookie outroAtletaCookie = cadastrar(
            "outro.menor." + suffix + "@scoutplay.test", "ATLETA", "2011-06-06", "733" + digits(suffix))
            .getResponse().getCookie("access_token");
        MvcResult responsavel = cadastrar(
            "responsavel." + suffix + "@scoutplay.test", "RESPONSAVEL", "1980-08-08", "823" + digits(suffix));
        Cookie responsavelCookie = responsavel.getResponse().getCookie("access_token");
        String responsavelUsername = username(responsavel);

        // atleta não pode criar convite de responsável
        mvc.perform(post("/api/user/{username}/responsavel", menorUsername).cookie(outroAtletaCookie))
            .andExpect(status().isForbidden());

        // convite fica pendente e ainda não vincula
        mvc.perform(post("/api/user/{username}/responsavel", menorUsername).cookie(responsavelCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("PENDENTE"))
            .andExpect(jsonPath("$.data.responsavel.username").value(responsavelUsername));
        mvc.perform(get("/api/user").param("user", menorUsername))
            .andExpect(jsonPath("$.data.detalhesPerfil.possuiResponsavel").value(false))
            .andExpect(jsonPath("$.data.detalhesPerfil.CONVITES_RESPONSAVEL").doesNotExist());

        // outro atleta não vê nem aceita o convite alheio
        mvc.perform(get("/api/convites-responsavel").cookie(outroAtletaCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(post("/api/convites-responsavel/{responsavel}/aceitar", responsavelUsername)
                .cookie(outroAtletaCookie))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/user").param("user", menorUsername))
            .andExpect(jsonPath("$.data.detalhesPerfil.possuiResponsavel").value(false));

        // o atleta convidado vê e aceita
        mvc.perform(get("/api/convites-responsavel").cookie(menorCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data[0].responsavel.username").value(responsavelUsername))
            .andExpect(jsonPath("$.data[0].status").value("PENDENTE"));
        mvc.perform(post("/api/convites-responsavel/{responsavel}/aceitar", responsavelUsername)
                .cookie(menorCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("ACEITO"));
        mvc.perform(get("/api/user").param("user", menorUsername))
            .andExpect(jsonPath("$.data.detalhesPerfil.RESPONSAVEL").doesNotExist())
            .andExpect(jsonPath("$.data.detalhesPerfil.possuiResponsavel").value(true));
        mvc.perform(get("/api/convites-responsavel").cookie(menorCookie))
            .andExpect(jsonPath("$.data.length()").value(0));
    }

    /** T21 (D7): responsável acha o atleta pela busca e convida sem digitar URL; maior não recebe convite. */
    @Test
    void responsavelEncontraAtletaNaBuscaEConvidaSoOMenor() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        // nome só com letras e único neste teste (dígitos viram letras: 0→a, 1→b...)
        String nomeBusca = "Busca" + digits(suffix).chars()
            .mapToObj(c -> String.valueOf((char) ('a' + c - '0'))).collect(java.util.stream.Collectors.joining());
        cadastrar("busca.menor." + suffix + "@scoutplay.test", "ATLETA", "2012-03-03", "743" + digits(suffix), nomeBusca);
        cadastrar("busca.maior." + suffix + "@scoutplay.test", "ATLETA", "1999-03-03", "753" + digits(suffix), nomeBusca);
        Cookie responsavelCookie = cadastrar(
            "busca.resp." + suffix + "@scoutplay.test", "RESPONSAVEL", "1980-08-08", "843" + digits(suffix))
            .getResponse().getCookie("access_token");

        MvcResult busca = mvc.perform(get("/api/atletas").param("nome", nomeBusca).cookie(responsavelCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.length()").value(2))
            .andReturn();

        String menorUsername = null;
        String maiorUsername = null;
        for (JsonNode card : objectMapper.readTree(busca.getResponse().getContentAsString()).path("data")) {
            if (card.path("idade").asInt() < 18) menorUsername = card.path("username").asText();
            else maiorUsername = card.path("username").asText();
        }
        assertThat(menorUsername).isNotNull();
        assertThat(maiorUsername).isNotNull();

        mvc.perform(get("/api/user/{username}/responsavel", menorUsername).cookie(responsavelCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("NENHUM"));
        mvc.perform(post("/api/user/{username}/responsavel", menorUsername).cookie(responsavelCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("PENDENTE"));
        mvc.perform(post("/api/user/{username}/responsavel", maiorUsername).cookie(responsavelCookie))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void recusarConviteDeResponsavelNaoVincula() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        MvcResult menor = cadastrar(
            "recusa." + suffix + "@scoutplay.test", "ATLETA", "2012-03-03", "743" + digits(suffix));
        Cookie menorCookie = menor.getResponse().getCookie("access_token");
        String menorUsername = username(menor);
        MvcResult responsavel = cadastrar(
            "resp.recusa." + suffix + "@scoutplay.test", "RESPONSAVEL", "1981-04-04", "843" + digits(suffix));
        Cookie responsavelCookie = responsavel.getResponse().getCookie("access_token");
        String responsavelUsername = username(responsavel);

        mvc.perform(post("/api/user/{username}/responsavel", menorUsername).cookie(responsavelCookie))
            .andExpect(status().isOk());
        mvc.perform(post("/api/convites-responsavel/{responsavel}/recusar", responsavelUsername)
                .cookie(menorCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("RECUSADO"));

        mvc.perform(get("/api/user").param("user", menorUsername))
            .andExpect(jsonPath("$.data.detalhesPerfil.possuiResponsavel").value(false));
        mvc.perform(get("/api/convites-responsavel").cookie(menorCookie))
            .andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(post("/api/convites-responsavel/{responsavel}/aceitar", responsavelUsername)
                .cookie(menorCookie))
            .andExpect(status().isNotFound());
    }

    @Test
    void responsavelCancelaConviteEDesfazVinculo() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        MvcResult menor = cadastrar(
            "desfaz." + suffix + "@scoutplay.test", "ATLETA", "2012-05-05", "753" + digits(suffix));
        Cookie menorCookie = menor.getResponse().getCookie("access_token");
        String menorUsername = username(menor);
        MvcResult responsavel = cadastrar(
            "resp.desfaz." + suffix + "@scoutplay.test", "RESPONSAVEL", "1982-05-05", "853" + digits(suffix));
        Cookie responsavelCookie = responsavel.getResponse().getCookie("access_token");
        String responsavelUsername = username(responsavel);
        Cookie outroResponsavelCookie = cadastrar(
            "resp.outro." + suffix + "@scoutplay.test", "RESPONSAVEL", "1983-06-06", "863" + digits(suffix))
            .getResponse().getCookie("access_token");

        // cancelar sem convite → 404
        mvc.perform(delete("/api/user/{username}/responsavel/convite", menorUsername).cookie(responsavelCookie))
            .andExpect(status().isNotFound());

        // convite criado e cancelado some da lista do atleta
        mvc.perform(post("/api/user/{username}/responsavel", menorUsername).cookie(responsavelCookie))
            .andExpect(status().isOk());
        mvc.perform(get("/api/user/{username}/responsavel", menorUsername).cookie(responsavelCookie))
            .andExpect(jsonPath("$.data.status").value("PENDENTE"));
        mvc.perform(delete("/api/user/{username}/responsavel/convite", menorUsername).cookie(outroResponsavelCookie))
            .andExpect(status().isNotFound());
        mvc.perform(delete("/api/user/{username}/responsavel/convite", menorUsername).cookie(responsavelCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("CANCELADO"));
        mvc.perform(get("/api/convites-responsavel").cookie(menorCookie))
            .andExpect(jsonPath("$.data.length()").value(0));

        // novo convite aceito → vínculo
        mvc.perform(post("/api/user/{username}/responsavel", menorUsername).cookie(responsavelCookie))
            .andExpect(status().isOk());
        mvc.perform(post("/api/convites-responsavel/{responsavel}/aceitar", responsavelUsername).cookie(menorCookie))
            .andExpect(status().isOk());
        mvc.perform(get("/api/user/{username}/responsavel", menorUsername).cookie(responsavelCookie))
            .andExpect(jsonPath("$.data.status").value("ACEITO"));

        // nem o próprio atleta nem outro responsável desfazem o vínculo
        mvc.perform(delete("/api/user/{username}/responsavel", menorUsername).cookie(menorCookie))
            .andExpect(status().isForbidden());
        mvc.perform(delete("/api/user/{username}/responsavel", menorUsername).cookie(outroResponsavelCookie))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/user").param("user", menorUsername))
            .andExpect(jsonPath("$.data.detalhesPerfil.possuiResponsavel").value(true));

        // o responsável vinculado desfaz e pode convidar de novo
        mvc.perform(delete("/api/user/{username}/responsavel", menorUsername).cookie(responsavelCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("DESVINCULADO"));
        mvc.perform(get("/api/user").param("user", menorUsername))
            .andExpect(jsonPath("$.data.detalhesPerfil.possuiResponsavel").value(false));
        mvc.perform(post("/api/user/{username}/responsavel", menorUsername).cookie(responsavelCookie))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("PENDENTE"));
    }

    @Test
    void detalhesDePerfilAceitamSoCamposPermitidosEPerfilPublicoNaoExpoeCep() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        MvcResult cadastro = cadastrar(
            "campos." + suffix + "@scoutplay.test", "ATLETA", "2001-09-09", "923" + digits(suffix));
        Cookie cookieAcesso = cadastro.getResponse().getCookie("access_token");
        String username = objectMapper.readTree(cadastro.getResponse().getContentAsString())
            .path("data").path("username").asText();

        mvc.perform(post("/api/profile-detail").cookie(cookieAcesso)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("chave", "RESPONSAVEL", "valor", UUID.randomUUID().toString())))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false));

        mvc.perform(patch("/api/user").cookie(cookieAcesso)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"config\":{\"RESPONSAVEL\":\"x\"}}"))
            .andExpect(status().isBadRequest());

        mvc.perform(delete("/api/profile-detail").cookie(cookieAcesso)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("chave", "RESPONSAVEL")))
            .andExpect(status().isBadRequest());

        mvc.perform(post("/api/profile-detail").cookie(cookieAcesso)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("chave", "cep", "valor", "30100000")))
            .andExpect(status().isOk());
        mvc.perform(post("/api/profile-detail").cookie(cookieAcesso)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("chave", "posicao", "valor", "Atacante")))
            .andExpect(status().isOk());

        mvc.perform(get("/api/user").param("user", username))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.detalhesPerfil.posicao").value("Atacante"))
            .andExpect(jsonPath("$.data.detalhesPerfil.cep").doesNotExist())
            .andExpect(jsonPath("$.data.detalhesPerfil.RESPONSAVEL").doesNotExist())
            .andExpect(jsonPath("$.data.detalhesPerfil.possuiResponsavel").value(false));

        mvc.perform(get("/api/user").param("user", username).cookie(cookieAcesso))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.detalhesPerfil.cep").value("30100000"));
    }

    @Test
    void endpointsAutenticadosAceitamTokenPorHeaderBearerOuCookie() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        MvcResult cadastro = cadastrar(
            "bearer." + suffix + "@scoutplay.test", "ATLETA", "2000-10-10", "933" + digits(suffix));
        Cookie cookieAcesso = cadastro.getResponse().getCookie("access_token");
        String bearer = "Bearer " + cookieAcesso.getValue();
        String username = objectMapper.readTree(cadastro.getResponse().getContentAsString())
            .path("data").path("username").asText();
        String outroUsername = objectMapper.readTree(cadastrar(
                "seguido." + suffix + "@scoutplay.test", "ATLETA", "2000-11-11", "943" + digits(suffix))
                .getResponse().getContentAsString())
            .path("data").path("username").asText();

        mvc.perform(post("/api/profile-detail").header("Authorization", bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("chave", "cep", "valor", "30100000")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.data.cep").value("30100000"))
            .andExpect(jsonPath("$.data.data.possuiResponsavel").value(false));

        mvc.perform(post("/api/user/{username}/seguir", outroUsername).cookie(cookieAcesso))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true));

        mvc.perform(get("/api/user").param("user", username).header("Authorization", bearer))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.detalhesPerfil.cep").value("30100000"));
    }

    @Test
    void patchDePerfilCriaDetalhesQuandoAusentesERecusaFotoForaDoUpload() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        // adulto recém-cadastrado ainda não tem registro de DetalhePerfil (antes: NPE → 500)
        MvcResult cadastro = cadastrar(
            "patch." + suffix + "@scoutplay.test", "ATLETA", "2000-12-12", "953" + digits(suffix));
        Cookie cookieAcesso = cadastro.getResponse().getCookie("access_token");
        String username = username(cadastro);

        mvc.perform(patch("/api/user").cookie(cookieAcesso)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"config\":{\"posicao\":\"Volante\",\"cep\":\"30100000\"}}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.data.posicao").value("Volante"))
            .andExpect(jsonPath("$.data.data.cep").value("30100000"))
            .andExpect(jsonPath("$.data.data.possuiResponsavel").value(false))
            .andExpect(jsonPath("$.data.usuario").doesNotExist());

        mvc.perform(get("/api/user").param("user", username))
            .andExpect(jsonPath("$.data.detalhesPerfil.posicao").value("Volante"));

        // corpo sem config, valor não escalar e texto longo demais → 400
        mvc.perform(patch("/api/user").cookie(cookieAcesso)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/user").cookie(cookieAcesso)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"config\":{\"bio\":{\"a\":1}}}"))
            .andExpect(status().isBadRequest());
        mvc.perform(patch("/api/user").cookie(cookieAcesso)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"config\":{\"bio\":\"" + "x".repeat(501) + "\"}}"))
            .andExpect(status().isBadRequest());

        mvc.perform(patch("/api/user/info").cookie(cookieAcesso)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("nome", "Novo", "fotoPerfil", "https://externo.example/foto.png")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.data.fotoPerfil").exists());

        mvc.perform(get("/api/user").param("user", username))
            .andExpect(jsonPath("$.data.nome").value("Teste"));

        mvc.perform(patch("/api/user/info").cookie(cookieAcesso)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("nome", "  ")))
            .andExpect(status().isBadRequest());

        mvc.perform(patch("/api/user/info").cookie(cookieAcesso)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("nome", "Novo")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.nome").value("Novo"))
            .andExpect(jsonPath("$.data.sobrenome").value("Funcional"));

        // usuário sem sobrenome: o front envia "" e o salvamento não pode falhar
        mvc.perform(patch("/api/user/info").cookie(cookieAcesso)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("nome", "Novo", "sobrenome", "", "username", username)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.sobrenome").value(""))
            .andExpect(jsonPath("$.data.username").value(username));
    }

    @Test
    void exclusaoDeContaApagaDadosLoginFalhaEPerfilRetorna404() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "exclui." + suffix + "@scoutplay.test";
        MvcResult atleta = cadastrar(email, "ATLETA", "2000-04-04", "913" + digits(suffix));
        Cookie atletaCookie = atleta.getResponse().getCookie("access_token");
        String atletaUsername = username(atleta);
        MvcResult olheiro = cadastrar(
            "olheiro.exclui." + suffix + "@scoutplay.test", "OLHEIRO", "1985-04-04", "923" + digits(suffix));
        Cookie olheiroCookie = olheiro.getResponse().getCookie("access_token");
        String olheiroUsername = username(olheiro);

        String midiaAtleta = null;
        String midiaOlheiro = null;
        try {
            JsonNode postAtleta = publicarImagem(atletaCookie);
            midiaAtleta = postAtleta.path("src").asText();
            String postAtletaId = postAtleta.path("url").asText();
            JsonNode postOlheiro = publicarImagem(olheiroCookie);
            midiaOlheiro = postOlheiro.path("src").asText();
            String postOlheiroId = postOlheiro.path("url").asText();

            // o atleta comenta no post do olheiro; o olheiro segue e guarda o atleta na shortlist
            mvc.perform(post("/api/post/{id}/comment", postOlheiroId).cookie(atletaCookie)
                    .contentType(MediaType.APPLICATION_JSON).content(json("texto", "meu telefone é 9999")))
                .andExpect(status().isOk());
            mvc.perform(post("/api/user/{u}/seguir", atletaUsername).cookie(olheiroCookie))
                .andExpect(status().isOk());
            mvc.perform(post("/api/user/{u}/shortlist", atletaUsername).cookie(olheiroCookie))
                .andExpect(status().isOk());

            // senha errada não exclui
            mvc.perform(delete("/api/user").cookie(atletaCookie)
                    .contentType(MediaType.APPLICATION_JSON).content(json("senha", "SenhaErrada1!")))
                .andExpect(status().isBadRequest());
            mvc.perform(get("/api/user").param("user", atletaUsername))
                .andExpect(status().isOk());

            mvc.perform(delete("/api/user").cookie(atletaCookie)
                    .contentType(MediaType.APPLICATION_JSON).content(json("senha", "Senha123!")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(true))
                .andExpect(cookie().maxAge("access_token", 0));

            // critério de aceite: login falha e o perfil some
            mvc.perform(post("/api/login").with(ipDistinto())
                    .contentType(MediaType.APPLICATION_JSON).content(json("email", email, "senha", "Senha123!")))
                .andExpect(status().isUnauthorized());
            mvc.perform(get("/api/user").param("user", atletaUsername))
                .andExpect(status().isNotFound());

            // o token antigo não abre mais sessão
            mvc.perform(get("/api/session").cookie(atletaCookie))
                .andExpect(status().isUnauthorized());

            // posts e mídia removidos; comentário em post alheio fica sem o texto original
            mvc.perform(get("/api/post/{id}", postAtletaId))
                .andExpect(status().isNotFound());
            org.junit.jupiter.api.Assertions.assertFalse(Files.exists(Path.of("uploads/media").resolve(midiaAtleta)));
            mvc.perform(get("/api/post/{id}/comments", postOlheiroId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].texto").value("[comentário removido]"))
                .andExpect(jsonPath("$.data[0].por.username").value(org.hamcrest.Matchers.not(atletaUsername)));

            // vínculos com outros usuários foram desfeitos
            mvc.perform(get("/api/shortlist").cookie(olheiroCookie))
                .andExpect(jsonPath("$.data.length()").value(0));
            mvc.perform(get("/api/user").param("user", olheiroUsername))
                .andExpect(jsonPath("$.data.seguindo").value(0));
        } finally {
            for (String midia : new String[] {midiaAtleta, midiaOlheiro}) {
                if (midia != null && !midia.isBlank()) Files.deleteIfExists(Path.of("uploads/media").resolve(midia));
            }
        }
    }

    @Test
    void exclusaoDaContaDoResponsavelDesfazOVinculoDoAtleta() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        MvcResult menor = cadastrar(
            "menor.exclui." + suffix + "@scoutplay.test", "ATLETA", "2012-03-03", "933" + digits(suffix));
        Cookie menorCookie = menor.getResponse().getCookie("access_token");
        String menorUsername = username(menor);
        MvcResult responsavel = cadastrar(
            "resp.exclui." + suffix + "@scoutplay.test", "RESPONSAVEL", "1980-03-03", "943" + digits(suffix));
        Cookie responsavelCookie = responsavel.getResponse().getCookie("access_token");
        String responsavelUsername = username(responsavel);

        mvc.perform(post("/api/user/{u}/responsavel", menorUsername).cookie(responsavelCookie))
            .andExpect(status().isOk());
        mvc.perform(post("/api/convites-responsavel/{r}/aceitar", responsavelUsername).cookie(menorCookie))
            .andExpect(status().isOk());
        mvc.perform(get("/api/user").param("user", menorUsername))
            .andExpect(jsonPath("$.data.detalhesPerfil.possuiResponsavel").value(true));

        mvc.perform(delete("/api/user").cookie(responsavelCookie)
                .contentType(MediaType.APPLICATION_JSON).content(json("senha", "Senha123!")))
            .andExpect(status().isOk());

        mvc.perform(get("/api/user").param("user", menorUsername))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.detalhesPerfil.possuiResponsavel").value(false));
    }

    @Test
    void textosNoLimiteDaValidacaoSaoGravadosEAcimaDeleRetornam400() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Cookie atletaCookie = cadastrar(
            "limite." + suffix + "@scoutplay.test", "ATLETA", "2000-06-06", "533" + digits(suffix))
            .getResponse().getCookie("access_token");
        byte[] png = new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};

        // descrição acima de 1000 é barrada pela validação, sem gravar arquivo
        mvc.perform(multipart("/api/post/")
                .file(new MockMultipartFile("arquivo", "jogada.png", "image/png", png))
                .param("titulo", "Lance")
                .param("descricao", "d".repeat(1001))
                .cookie(atletaCookie))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false));

        String filename = null;
        try {
            // título com 120 e descrição com 1000 cabem na coluna (antes: VARCHAR(255) → 500)
            MvcResult resultado = mvc.perform(multipart("/api/post/")
                    .file(new MockMultipartFile("arquivo", "jogada.png", "image/png", png))
                    .param("titulo", "t".repeat(120))
                    .param("descricao", "d".repeat(1000))
                    .cookie(atletaCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();
            JsonNode post = objectMapper.readTree(resultado.getResponse().getContentAsString()).path("data");
            filename = post.path("src").asText();
            String postId = post.path("url").asText();

            mvc.perform(post("/api/post/{id}/comment", postId).cookie(atletaCookie)
                    .contentType(MediaType.APPLICATION_JSON).content(json("texto", "c".repeat(1000))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
            mvc.perform(post("/api/post/{id}/comment", postId).cookie(atletaCookie)
                    .contentType(MediaType.APPLICATION_JSON).content(json("texto", "c".repeat(1001))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        } finally {
            if (filename != null && !filename.isBlank()) {
                Files.deleteIfExists(Path.of("uploads/media").resolve(filename));
            }
        }
    }

    /** Datas saem em ISO-8601 com offset ("...-03:00" ou "...Z") para o navegador saber o fuso. */
    private static final String ISO_COM_FUSO =
        "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?(Z|[+-]\\d{2}:\\d{2})$";

    @Test
    void datasDeAvaliacaoEPostSaemComFuso() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        MvcResult atleta = cadastrar(
            "fuso.atleta." + suffix + "@scoutplay.test", "ATLETA", "2002-02-02", "823" + digits(suffix));
        Cookie atletaCookie = atleta.getResponse().getCookie("access_token");
        Cookie olheiroCookie = cadastrar(
            "fuso.olheiro." + suffix + "@scoutplay.test", "OLHEIRO", "1985-03-03", "923" + digits(suffix))
            .getResponse().getCookie("access_token");

        MvcResult avaliacao = mvc.perform(post("/api/user/{username}/avaliar", username(atleta))
                .cookie(olheiroCookie)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nota\":7}"))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode corpo = objectMapper.readTree(avaliacao.getResponse().getContentAsString());
        assertThat(corpo.path("data").path("criadoEm").asText()).matches(ISO_COM_FUSO);
        assertThat(corpo.path("timestamp").asText()).matches(ISO_COM_FUSO);

        JsonNode post = publicarImagem(atletaCookie);
        try {
            assertThat(post.path("criadoEm").asText()).matches(ISO_COM_FUSO);
        } finally {
            Files.deleteIfExists(Path.of("uploads/media").resolve(post.path("src").asText()));
        }
    }

    private JsonNode publicarImagem(Cookie autor) throws Exception {
        byte[] png = new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};
        MvcResult resultado = mvc.perform(multipart("/api/post/")
                .file(new MockMultipartFile("arquivo", "jogada.png", "image/png", png))
                .param("titulo", "Lance")
                .param("descricao", "Descrição")
                .cookie(autor))
            .andExpect(status().isOk())
            .andReturn();
        return objectMapper.readTree(resultado.getResponse().getContentAsString()).path("data");
    }

    private MvcResult cadastrar(String email, String tipo, String nascimento, String cpfPrefix) throws Exception {
        return cadastrar(email, tipo, nascimento, cpfPrefix, "Teste");
    }

    private MvcResult cadastrar(String email, String tipo, String nascimento, String cpfPrefix, String nome)
            throws Exception {
        String cpf = (cpfPrefix + "00000000000").substring(0, 11);
        return mvc.perform(post("/api/signup")
                .with(ipDistinto())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "nome":"%s",
                      "sobrenome":"Funcional",
                      "email":"%s",
                      "senha":"Senha123!",
                      "dataNascimento":"%s",
                      "tipoConta":"%s",
                      "cpf":"%s"
                    }
                    """.formatted(nome, email, nascimento, tipo, cpf)))
            .andExpect(status().isOk())
            .andExpect(cookie().exists("access_token"))
            .andReturn();
    }

    /** Cada cadastro vem de um IP diferente para não esbarrar no limite de 10/min do RateLimitFilter. */
    private static org.springframework.test.web.servlet.request.RequestPostProcessor ipDistinto() {
        int n = CONTADOR_IP.incrementAndGet();
        return request -> {
            request.setRemoteAddr("10.0." + (n / 250) + "." + (n % 250 + 1));
            return request;
        };
    }

    private static final java.util.concurrent.atomic.AtomicInteger CONTADOR_IP =
        new java.util.concurrent.atomic.AtomicInteger();

    private String username(MvcResult cadastro) throws Exception {
        return objectMapper.readTree(cadastro.getResponse().getContentAsString())
            .path("data").path("username").asText();
    }

    private String json(String... values) throws Exception {
        java.util.Map<String, String> body = new java.util.LinkedHashMap<>();
        for (int i = 0; i < values.length; i += 2) body.put(values[i], values[i + 1]);
        return objectMapper.writeValueAsString(body);
    }

    private String digits(String value) {
        String digits = value.replaceAll("[^0-9]", "");
        return (digits + "00000000").substring(0, 8);
    }
}
