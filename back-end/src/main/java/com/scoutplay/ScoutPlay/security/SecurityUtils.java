package com.scoutplay.ScoutPlay.security;

import java.util.Optional;
import java.util.UUID;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Acesso ao usuário autenticado. O {@link JwtAuthenticationFilter} preenche o
 * SecurityContext a partir do cookie {@code access_token} ou do header
 * {@code Authorization: Bearer}; os controllers leem daqui, nunca do cookie.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /** Alias do usuário logado, ou {@code null} se a requisição é anônima. */
    public static String currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || authentication instanceof AnonymousAuthenticationToken
                || authentication.getPrincipal() == null) {
            return null;
        }
        return authentication.getPrincipal().toString();
    }

    /** Alias do usuário logado em rota autenticada; sem login lança 401. */
    public static UUID usuarioLogadoId() {
        return usuarioLogadoIdOpcional()
            .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Usuário não autenticado"));
    }

    /** Alias do usuário logado em rota pública (vazio se anônimo). */
    public static Optional<UUID> usuarioLogadoIdOpcional() {
        return Optional.ofNullable(currentUserId()).map(UUID::fromString);
    }

    public static boolean hasUserType(String userType) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if (authority.getAuthority().equals("ROLE_" + userType)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isOwner(String resourceOwnerId) {
        return resourceOwnerId != null && resourceOwnerId.equals(currentUserId());
    }
}
