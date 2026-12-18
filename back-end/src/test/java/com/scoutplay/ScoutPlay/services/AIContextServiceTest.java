package com.scoutplay.ScoutPlay.services;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.Map;

import com.scoutplay.ScoutPlay.models.DetalhePerfil;
import com.scoutplay.ScoutPlay.models.TipoConta;
import com.scoutplay.ScoutPlay.models.Usuario;
import com.scoutplay.ScoutPlay.repositories.AvaliacaoRepository;
import com.scoutplay.ScoutPlay.repositories.DetalhePerfilRepository;
import com.scoutplay.ScoutPlay.repositories.UsuarioRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AIContextService - contexto de atletas para a IA")
class AIContextServiceTest {

    @InjectMocks
    private AIContextService aiContextService;

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private DetalhePerfilRepository detalhePerfilRepository;
    @Mock private AvaliacaoRepository avaliacaoRepository;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(aiContextService, "maxAthletes", 100);

        Usuario menor = atleta("Joaozinho", "Menorzinho", LocalDate.now().minusYears(15));
        Usuario quaseAdulto = atleta("Pedrinho", "Dezessete", LocalDate.now().minusYears(18).plusDays(1));
        Usuario semNascimento = atleta("Semdata", "Desconhecido", null);
        Usuario adulto = atleta("Carlos", "Adulto", LocalDate.now().minusYears(22));

        when(usuarioRepository.findAllAtivosByTipoContaId(eq(TipoConta.ATLETA), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(menor, quaseAdulto, semNascimento, adulto)));
        when(avaliacaoRepository.findByAtleta(any())).thenReturn(List.of());

        DetalhePerfil detalheMenor = mock(DetalhePerfil.class);
        Map<String, Object> dados = new HashMap<>();
        dados.put("posicao", "Atacante");
        dados.put("clubesAnteriores", "Escolinha do Joaozinho Menorzinho");
        when(detalheMenor.getData()).thenReturn(dados);
        lenient().when(detalhePerfilRepository.getByUsuario(any())).thenReturn(null);
        lenient().when(detalhePerfilRepository.getByUsuario(menor)).thenReturn(detalheMenor);
    }

    @Test
    @DisplayName("provedor externo: nenhum nome de atleta menor (ou sem idade) aparece no contexto")
    void contextoExternoNaoTemNomeDeMenor() {
        String contexto = aiContextService.montarContexto(true);

        for (String nome : List.of("Joaozinho", "Menorzinho", "Pedrinho", "Dezessete", "Semdata", "Desconhecido")) {
            assertFalse(contexto.contains(nome), "nome de menor vazou no contexto: " + nome);
        }
        assertTrue(contexto.contains("Atleta menor de idade #1, 15 anos"));
        assertTrue(contexto.contains("Atleta menor de idade #2, 17 anos"));
        assertTrue(contexto.contains("Atleta menor de idade #3"));
        assertTrue(contexto.contains("Atleta: Carlos Adulto, 22 anos"), "adulto continua com nome");
        assertTrue(contexto.contains("Posição: Atacante"), "dados esportivos do menor continuam");
        assertFalse(contexto.contains("Clubes anteriores"), "texto livre do menor fica de fora");
    }

    @Test
    @DisplayName("IA local: contexto mantém os nomes")
    void contextoLocalMantemNomes() {
        String contexto = aiContextService.montarContexto(false);

        assertTrue(contexto.contains("Atleta: Joaozinho Menorzinho, 15 anos"));
        assertTrue(contexto.contains("Atleta: Carlos Adulto, 22 anos"));
        assertFalse(contexto.contains("menor de idade #"));
        assertTrue(contexto.contains("Clubes anteriores: Escolinha do Joaozinho Menorzinho"));
    }

    private Usuario atleta(String nome, String sobrenome, LocalDate nascimento) {
        return new Usuario(nome, sobrenome, nome.toLowerCase() + "@x.com", "hash", nascimento);
    }
}
