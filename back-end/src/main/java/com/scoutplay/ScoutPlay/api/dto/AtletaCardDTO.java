package com.scoutplay.ScoutPlay.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AtletaCardDTO {
    private String username;
    private String nome;
    private String sobrenome;
    private String iniciais;
    private String fotoPerfil;
    private Integer idade;
    private String posicao;
    private String peDominante;
    private String clubesAnteriores;
    private long seguidores;
    /**
     * Situação do convite do responsável logado com este atleta ({@code NENHUM}, {@code PENDENTE}
     * ou {@code ACEITO}, ver {@code ConviteResponsavelDTO}). Só vem quando quem busca é
     * RESPONSAVEL; para os demais o campo nem aparece no JSON.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String situacaoConvite;
}
