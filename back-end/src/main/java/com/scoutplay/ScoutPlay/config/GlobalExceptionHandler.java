package com.scoutplay.ScoutPlay.config;

import com.scoutplay.ScoutPlay.api.response.ApiResponse;
import com.scoutplay.ScoutPlay.exceptions.ConflictException;
import com.scoutplay.ScoutPlay.exceptions.CredenciaisInvalidasException;
import com.scoutplay.ScoutPlay.exceptions.ResourceNotFoundException;
import com.scoutplay.ScoutPlay.exceptions.ServiceUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Manipulador global de exceções
 * Padroniza respostas de erro da API
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** Limite de upload configurado (spring.servlet.multipart.max-file-size), usado na mensagem do 413. */
    @Value("${spring.servlet.multipart.max-file-size:10MB}")
    private String limiteUpload;

    /**
     * Trata erros de validação do JSR-380
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleValidationExceptions(
            MethodArgumentNotValidException ex, WebRequest request) {

        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
            errors.put(error.getField(), error.getDefaultMessage())
        );

        ApiResponse<Map<String, String>> response = ApiResponse.<Map<String, String>>builder()
            .success(false)
            .errorCode("VALIDATION_ERROR")
            .message("Erro de validação nos campos fornecidos")
            .data(errors)
            .timestamp(LocalDateTime.now())
            .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleInvalidJson(
            HttpMessageNotReadableException ex, WebRequest request) {

        ApiResponse<Void> response = ApiResponse.<Void>builder()
            .success(false)
            .errorCode("INVALID_REQUEST")
            .message("Corpo da requisição inválido ou mal formatado")
            .timestamp(LocalDateTime.now())
            .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<ApiResponse<Void>> handleConflictException(
            ConflictException ex, WebRequest request) {

        ApiResponse<Void> response = ApiResponse.<Void>builder()
            .success(false)
            .errorCode("CONFLICT")
            .message(ex.getMessage())
            .timestamp(LocalDateTime.now())
            .build();

        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleIllegalArgumentException(
            IllegalArgumentException ex, WebRequest request) {

        ApiResponse<Void> response = ApiResponse.<Void>builder()
            .success(false)
            .errorCode("BAD_REQUEST")
            .message(ex.getMessage())
            .timestamp(LocalDateTime.now())
            .build();

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    /**
     * Login com credenciais inválidas: 401 (RF-04), com a mensagem genérica da exceção
     */
    @ExceptionHandler(CredenciaisInvalidasException.class)
    public ResponseEntity<ApiResponse<Void>> handleCredenciaisInvalidas(
            CredenciaisInvalidasException ex, WebRequest request) {

        ApiResponse<Void> response = ApiResponse.<Void>builder()
            .success(false)
            .errorCode("UNAUTHORIZED")
            .message(ex.getMessage())
            .timestamp(LocalDateTime.now())
            .build();

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDeniedException(
            AccessDeniedException ex, WebRequest request) {

        ApiResponse<Void> response = ApiResponse.<Void>builder()
            .success(false)
            .errorCode("FORBIDDEN")
            .message(ex.getMessage() != null ? ex.getMessage() : "Acesso negado")
            .timestamp(LocalDateTime.now())
            .build();

        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Void>> handleAuthenticationException(
            AuthenticationException ex, WebRequest request) {

        ApiResponse<Void> response = ApiResponse.<Void>builder()
            .success(false)
            .errorCode("UNAUTHORIZED")
            .message("Usuário não autenticado")
            .timestamp(LocalDateTime.now())
            .build();

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
    }

    /**
     * Trata exceções de recurso não encontrado
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleResourceNotFoundException(
            ResourceNotFoundException ex, WebRequest request) {

        ApiResponse<Void> response = ApiResponse.<Void>builder()
            .success(false)
            .errorCode("RESOURCE_NOT_FOUND")
            .message(ex.getMessage() != null ? ex.getMessage() : "Recurso não encontrado")
            .timestamp(LocalDateTime.now())
            .build();

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    /**
     * Rota inexistente: 404 em vez de cair no handler genérico (500).
     * NoResourceFoundException é a que o Spring Boot 3.2+ lança por padrão;
     * NoHandlerFoundException cobre a configuração antiga (throw-exception-if-no-handler-found).
     */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<ApiResponse<Void>> handleRotaNaoEncontrada(
            Exception ex, WebRequest request) {

        ApiResponse<Void> response = ApiResponse.<Void>builder()
            .success(false)
            .errorCode("NOT_FOUND")
            .message("Rota não encontrada")
            .timestamp(LocalDateTime.now())
            .build();

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
    }

    /**
     * Rota existe, mas não com esse método HTTP (ex.: PUT /api/login): 405 com o cabeçalho Allow.
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMetodoNaoSuportado(
            HttpRequestMethodNotSupportedException ex, WebRequest request) {

        ApiResponse<Void> response = ApiResponse.<Void>builder()
            .success(false)
            .errorCode("METHOD_NOT_ALLOWED")
            .message("Método " + ex.getMethod() + " não permitido nesta rota")
            .timestamp(LocalDateTime.now())
            .build();

        HttpHeaders headers = new HttpHeaders();
        if (ex.getSupportedHttpMethods() != null) {
            headers.setAllow(ex.getSupportedHttpMethods());
        }
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).headers(headers).body(response);
    }

    /**
     * Arquivo acima do limite de upload: 413 em vez de cair no handler genérico (500).
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleUploadGrandeDemais(
            MaxUploadSizeExceededException ex, WebRequest request) {

        ApiResponse<Void> response = ApiResponse.<Void>builder()
            .success(false)
            .errorCode("PAYLOAD_TOO_LARGE")
            .message("Arquivo maior que o limite de " + limiteUpload + ".")
            .timestamp(LocalDateTime.now())
            .build();

        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(response);
    }

    @ExceptionHandler(ServiceUnavailableException.class)
    public ResponseEntity<ApiResponse<Void>> handleServiceUnavailable(
            ServiceUnavailableException ex, WebRequest request) {

        ApiResponse<Void> response = ApiResponse.<Void>builder()
            .success(false)
            .errorCode("SERVICE_UNAVAILABLE")
            .message(ex.getMessage())
            .timestamp(LocalDateTime.now())
            .build();

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
    }

    /**
     * Trata exceções genéricas não capturadas
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGlobalException(
            Exception ex, WebRequest request) {

        log.error("Erro não tratado: ", ex);

        ApiResponse<Void> response = ApiResponse.<Void>builder()
            .success(false)
            .errorCode("INTERNAL_SERVER_ERROR")
            .message("Erro interno do servidor. Contate o administrador.")
            .timestamp(LocalDateTime.now())
            .build();

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
}
