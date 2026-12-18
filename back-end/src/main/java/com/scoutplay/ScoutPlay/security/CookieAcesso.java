package com.scoutplay.ScoutPlay.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Monta o cookie {@code access_token} que remove a sessão do navegador (logout e exclusão de conta). */
@Component
public class CookieAcesso {

    @Value("${app.cookie.secure:false}")
    private boolean cookieSecure;

    @Value("${app.cookie.same-site:Lax}")
    private String cookieSameSite;

    public ResponseCookie remover() {
        return ResponseCookie.from("access_token", null)
            .httpOnly(true)
            .secure(cookieSecure)
            .path("/")
            .maxAge(0) // pede ao cliente para remover o cookie de autenticação
            .sameSite(cookieSameSite)
            .build();
    }
}
