package com.scoutplay.ScoutPlay.api.dto;

/**
 * Convite de responsável para um atleta menor de idade.
 *
 * @param responsavel quem convidou (resumo público, sem dados pessoais)
 * @param atletaUsername atleta convidado
 * @param status {@code PENDENTE}, {@code ACEITO} ou {@code RECUSADO}
 */
public record ConviteResponsavelDTO(UserSummaryDTO responsavel, String atletaUsername, String status) {
    public static final String PENDENTE = "PENDENTE";
    public static final String ACEITO = "ACEITO";
    public static final String RECUSADO = "RECUSADO";
}
