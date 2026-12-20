package com.scoutplay.ScoutPlay.models;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Garante que a coluna "versao" (@Version de TabelaBase) tenha default 0,
 * para que o ddl-auto=update consiga criá-la em bancos que já têm dados.
 */
@SpringBootTest
@ActiveProfiles("test")
class TabelaBaseSchemaTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void colunaVersaoTemDefaultZero() {
        String padrao = jdbcTemplate.queryForObject(
                "SELECT COLUMN_DEFAULT FROM INFORMATION_SCHEMA.COLUMNS "
                        + "WHERE UPPER(TABLE_NAME) = 'T_USUARIO' AND UPPER(COLUMN_NAME) = 'VERSAO'",
                String.class);
        assertThat(padrao).isEqualTo("0");
    }

    /** Colunas de texto do tamanho do @Size dos DTOs (T24): antes eram VARCHAR(255). */
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({
        "T_COMENTARIO, TEXTO, 1000",
        "T_POST, DESCRICAO, 1000",
        "T_POST, TITULO, 120"
    })
    void colunasDeTextoTemOTamanhoDaValidacao(String tabela, String coluna, int tamanho) {
        Integer real = jdbcTemplate.queryForObject(
                "SELECT CHARACTER_MAXIMUM_LENGTH FROM INFORMATION_SCHEMA.COLUMNS "
                        + "WHERE UPPER(TABLE_NAME) = ? AND UPPER(COLUMN_NAME) = ?",
                Integer.class, tabela, coluna);
        assertThat(real).isEqualTo(tamanho);
    }

}
