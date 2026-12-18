package com.scoutplay.ScoutPlay.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

class SecurityUtilsTest {

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void usuarioAnonimoNaoTemId() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
            "chave", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS"))));

        assertNull(SecurityUtils.currentUserId());
        assertTrue(SecurityUtils.usuarioLogadoIdOpcional().isEmpty());
        assertThrows(AuthenticationCredentialsNotFoundException.class, SecurityUtils::usuarioLogadoId);
    }

    @Test
    void usuarioAutenticadoDevolveAliasDoToken() {
        UUID alias = UUID.randomUUID();
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(alias.toString(), null, List.of()));

        assertEquals(alias, SecurityUtils.usuarioLogadoId());
        assertEquals(alias, SecurityUtils.usuarioLogadoIdOpcional().orElseThrow());
    }
}
