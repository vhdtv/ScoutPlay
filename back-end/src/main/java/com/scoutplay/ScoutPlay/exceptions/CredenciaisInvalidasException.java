package com.scoutplay.ScoutPlay.exceptions;

/**
 * Login com e-mail inexistente ou senha errada. Vira 401 no GlobalExceptionHandler (RF-04).
 * A mensagem é sempre a mesma para não revelar quais e-mails têm conta.
 */
public class CredenciaisInvalidasException extends RuntimeException {
    public CredenciaisInvalidasException() {
        super("Email ou senha inválidos");
    }
}
