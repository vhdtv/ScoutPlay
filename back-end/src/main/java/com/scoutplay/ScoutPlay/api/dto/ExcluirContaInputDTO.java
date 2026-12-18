package com.scoutplay.ScoutPlay.api.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Corpo de {@code DELETE /api/user}: a senha atual confirma que é o dono da conta pedindo a exclusão. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExcluirContaInputDTO {
    @NotBlank(message = "Informe a senha para confirmar a exclusão")
    private String senha;
}
