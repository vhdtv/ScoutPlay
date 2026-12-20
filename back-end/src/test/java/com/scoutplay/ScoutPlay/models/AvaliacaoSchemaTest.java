package com.scoutplay.ScoutPlay.models;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.scoutplay.ScoutPlay.repositories.AvaliacaoRepository;
import com.scoutplay.ScoutPlay.repositories.UsuarioRepository;

/** T26: o banco garante no máximo uma avaliação por (atleta, olheiro), mesmo em corrida. */
@SpringBootTest
@ActiveProfiles("test")
class AvaliacaoSchemaTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AvaliacaoRepository avaliacaoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Test
    void indiceUnicoExisteNoSchema() {
        Integer quantidade = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS "
                        + "WHERE UPPER(TABLE_NAME) = 'T_AVALIACAO' AND CONSTRAINT_TYPE = 'UNIQUE' "
                        + "AND UPPER(CONSTRAINT_NAME) = 'UK_AVALIACAO_ATLETA_OLHEIRO'",
                Integer.class);
        assertThat(quantidade).isEqualTo(1);
    }

    @Test
    void bancoRecusaSegundaAvaliacaoDoMesmoOlheiroParaOMesmoAtleta() {
        Usuario atleta = salvarUsuario("atleta");
        Usuario olheiro = salvarUsuario("olheiro");
        avaliacaoRepository.save(new Avaliacao(atleta, olheiro, 7.0, "primeira", null));

        assertThatThrownBy(() -> avaliacaoRepository.save(new Avaliacao(atleta, olheiro, 9.0, "duplicada", null)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    private Usuario salvarUsuario(String prefixo) {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        Usuario u = new Usuario("Teste", "Schema", prefixo + "." + sufixo + "@scoutplay.test", "senha",
                LocalDate.of(2000, 1, 1));
        u.setUsername(prefixo + "_" + sufixo);
        return usuarioRepository.save(u);
    }
}
