package com.scoutplay.ScoutPlay.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileDetailInputDTO {
    @NotBlank(message = "Informe o campo")
    @JsonProperty("chave")
    private String chave;
    @NotBlank(message = "Informe o valor")
    @Size(max = 500, message = "O valor aceita no máximo 500 caracteres")
    @JsonProperty("valor")
    private String valor;

}
