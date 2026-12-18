package com.scoutplay.ScoutPlay.api.dto;

import java.util.Map;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Corpo de {@code PATCH /api/user}: campos de detalhe de perfil a gravar de uma vez.
 * Chaves e valores são conferidos em {@code CamposPerfil} (lista fechada, tamanho máximo).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PerfilConfigInputDTO {
    @NotEmpty(message = "Informe ao menos um campo de perfil")
    private Map<String, Object> config;
}
