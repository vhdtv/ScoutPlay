package com.scoutplay.ScoutPlay.controllers;

import com.scoutplay.ScoutPlay.exceptions.CredenciaisInvalidasException;
import com.scoutplay.ScoutPlay.api.dto.ClientLoginInputDTO;
import com.scoutplay.ScoutPlay.api.dto.ClientLoginOutputDTO;
import com.scoutplay.ScoutPlay.api.dto.UserSummaryDTO;
import com.scoutplay.ScoutPlay.security.CookieAcesso;
import com.scoutplay.ScoutPlay.security.JwtTokenProvider;
import com.scoutplay.ScoutPlay.services.AuthService;
import com.scoutplay.ScoutPlay.services.PasswordResetService;
import com.scoutplay.ScoutPlay.services.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Teste de fatia (só a camada web) do login e logout do {@link AuthController}.
 * O {@link AuthService} é simulado; a regra de senha fica no teste funcional.
 * Os filtros de segurança ficam desligados porque /api/login e /api/logout são rotas públicas.
 */
@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(CookieAcesso.class)
class LoginControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private PasswordResetService passwordResetService;

    @MockitoBean
    private UsuarioService usuarioService;

    // dependência do JwtAuthenticationFilter, que o @WebMvcTest carrega mesmo com filtros desligados
    @MockitoBean
    private JwtTokenProvider jwtTokenProvider;

    @Test
    void loginValidoDevolveUsuarioEGravaTokenEmCookieHttpOnly() throws Exception {
        UserSummaryDTO usuario = UserSummaryDTO.builder()
            .nome("Joao").sobrenome("Atleta").username("joao.atleta")
            .tipoConta(new String[] {"ATLETA"})
            .build();
        when(authService.autenticarUsuario(argThat(login ->
                "atleta@scoutplay.com".equals(login.getEmail()) && "Senha123!".equals(login.getSenha()))))
            .thenReturn(ClientLoginOutputDTO.builder()
                .tokenAcesso("jwt-atleta")
                .expiraEm(86_400_000L)
                .usuario(usuario)
                .build());

        mockMvc.perform(post("/api/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"atleta@scoutplay.com\",\"senha\":\"Senha123!\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.message").value("Login realizado com sucesso"))
            .andExpect(jsonPath("$.data.username").value("joao.atleta"))
            .andExpect(jsonPath("$.data.tipoConta[0]").value("ATLETA"))
            // o token só vai no cookie, nunca no corpo
            .andExpect(jsonPath("$.data.token").doesNotExist())
            .andExpect(jsonPath("$.data.tokenAcesso").doesNotExist())
            .andExpect(cookie().value("access_token", "jwt-atleta"))
            .andExpect(cookie().httpOnly("access_token", true))
            .andExpect(cookie().path("access_token", "/"))
            .andExpect(cookie().maxAge("access_token", 86_400));
    }

    @Test
    void credenciaisInvalidasRetornam401SemCookie() throws Exception {
        when(authService.autenticarUsuario(any(ClientLoginInputDTO.class)))
            .thenThrow(new CredenciaisInvalidasException());

        mockMvc.perform(post("/api/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"atleta@scoutplay.com\",\"senha\":\"errada\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"))
            .andExpect(jsonPath("$.message").value("Email ou senha inválidos"))
            .andExpect(cookie().doesNotExist("access_token"));
    }

    @Test
    void emailOuSenhaAusentesFalhamNaValidacaoSemChamarOServico() throws Exception {
        mockMvc.perform(post("/api/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"nao-e-email\",\"senha\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false));

        verifyNoInteractions(authService);
    }

    @Test
    void logoutApagaOCookieDeAcesso() throws Exception {
        mockMvc.perform(post("/api/logout"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(cookie().maxAge("access_token", 0))
            .andExpect(cookie().httpOnly("access_token", true));
    }
}
