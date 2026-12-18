package com.scoutplay.ScoutPlay.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AvaliacaoInputDTO {
    @NotNull
    @Min(1) @Max(10)
    private Double nota;
    // mesmo limite da coluna avaliacao.comentario (length = 500)
    @Size(max = 500, message = "O comentário deve ter no máximo 500 caracteres")
    private String comentario;
}
