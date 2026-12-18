package com.scoutplay.ScoutPlay.services;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Lista fechada das chaves de {@code DetalhePerfil}.
 *
 * <ul>
 *   <li>{@link #EDITAVEIS}: o próprio usuário pode gravar/remover pela API.</li>
 *   <li>{@link #PUBLICOS}: aparecem no perfil para qualquer visitante.</li>
 *   <li>{@link #PRIVADOS}: editáveis, mas só o dono do perfil vê (dados pessoais).</li>
 * </ul>
 * Chaves de sistema ({@code RESPONSAVEL}, {@code RESPONSAVEL_PENDENTE}, {@code CONVITES_RESPONSAVEL},
 * {@code shortlist})
 * só são gravadas pelos services e nunca saem no perfil.
 */
public final class CamposPerfil {

    public static final Set<String> PRIVADOS = Set.of("cep");

    public static final Set<String> PUBLICOS = Set.of(
        "posicao", "peDominante", "altura", "peso", "clubesAnteriores",
        "empresa", "regiao", "bio",
        // chaves antigas, só leitura (usuários cadastrados antes da padronização)
        "POSICAO", "PE_DOMINANTE", "CLUBE_QUE_PARTICIPOU");

    public static final Set<String> EDITAVEIS = Set.of(
        "posicao", "peDominante", "altura", "peso", "clubesAnteriores",
        "empresa", "regiao", "bio", "cep");

    /** Tamanho máximo de um valor de texto (a bio é o campo mais longo). */
    public static final int TAMANHO_MAXIMO_VALOR = 500;

    private CamposPerfil() {}

    /** Lança {@link IllegalArgumentException} (400) se a chave não puder ser editada pelo usuário. */
    public static void validarEditavel(String chave) {
        if (chave == null || !EDITAVEIS.contains(chave)) {
            throw new IllegalArgumentException("Campo de perfil não permitido: " + chave);
        }
    }

    /**
     * Lança {@link IllegalArgumentException} (400) se o valor não for texto, número ou booleano,
     * ou se o texto passar de {@link #TAMANHO_MAXIMO_VALOR} caracteres. Listas e objetos ficam de fora
     * para que o JSON do perfil não cresça sem controle.
     */
    public static void validarValor(String chave, Object valor) {
        if (!(valor instanceof String || valor instanceof Number || valor instanceof Boolean)) {
            throw new IllegalArgumentException("Valor inválido para o campo " + chave + ": use texto ou número");
        }
        if (valor instanceof String texto && texto.length() > TAMANHO_MAXIMO_VALOR) {
            throw new IllegalArgumentException(
                "O campo " + chave + " aceita no máximo " + TAMANHO_MAXIMO_VALOR + " caracteres");
        }
    }

    public static void validarEditaveis(Map<String, Object> dados) {
        if (dados == null || dados.isEmpty()) {
            throw new IllegalArgumentException("Informe ao menos um campo de perfil");
        }
        dados.forEach((chave, valor) -> {
            validarEditavel(chave);
            validarValor(chave, valor);
        });
    }

    /**
     * Projeção do perfil para exibição: só chaves públicas, mais as privadas quando
     * quem vê é o dono. Acrescenta {@code possuiResponsavel} sem expor o id do responsável.
     */
    public static Map<String, Object> projetar(Map<String, Object> dados, boolean donoDoPerfil) {
        Map<String, Object> resultado = new HashMap<>();
        dados.forEach((chave, valor) -> {
            if (PUBLICOS.contains(chave) || (donoDoPerfil && PRIVADOS.contains(chave))) {
                resultado.put(chave, valor);
            }
        });
        resultado.put("possuiResponsavel", dados.get("RESPONSAVEL") != null);
        return resultado;
    }
}
