package com.scoutplay.ScoutPlay.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.scoutplay.ScoutPlay.exceptions.ConflictException;
import com.scoutplay.ScoutPlay.exceptions.ResourceNotFoundException;
import com.scoutplay.ScoutPlay.models.Avaliacao;
import com.scoutplay.ScoutPlay.models.TipoConta;
import com.scoutplay.ScoutPlay.models.Usuario;
import com.scoutplay.ScoutPlay.repositories.AvaliacaoRepository;
import com.scoutplay.ScoutPlay.repositories.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
@DisplayName("AvaliacaoService - regras de avaliação (T18 / D6)")
class AvaliacaoServiceTest {

    @InjectMocks
    private AvaliacaoService avaliacaoService;

    @Mock
    private AvaliacaoRepository avaliacaoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private TipoContaService tipoContaService;

    private Usuario olheiro;
    private Usuario atleta;

    @BeforeEach
    void setUp() {
        olheiro = usuario("olheiro_teste");
        atleta = usuario("atleta_teste");
    }

    @Test
    @DisplayName("Primeira avaliação de um atleta cria um registro novo")
    void primeiraAvaliacaoCria() {
        when(usuarioRepository.findByUsernameIgnoreCase("atleta_teste")).thenReturn(atleta);
        when(tipoContaService.verificarTipoConta(atleta, TipoConta.ATLETA)).thenReturn(true);
        when(avaliacaoRepository.findFirstByAtletaAndOlheiroOrderByIdAsc(atleta, olheiro)).thenReturn(Optional.empty());
        when(avaliacaoRepository.save(any(Avaliacao.class))).thenAnswer(inv -> inv.getArgument(0));

        Avaliacao resultado = avaliacaoService.avaliar(olheiro, "atleta_teste", 7.0, "bom passe");

        assertSame(atleta, resultado.getAtleta());
        assertSame(olheiro, resultado.getOlheiro());
        assertEquals(7.0, resultado.getNota());
        assertEquals("bom passe", resultado.getComentario());
    }

    @Test
    @DisplayName("Avaliar de novo o mesmo atleta atualiza a avaliação existente (D6)")
    void segundaAvaliacaoAtualiza() {
        Avaliacao existente = new Avaliacao(atleta, olheiro, 5.0, "antiga", null);
        when(usuarioRepository.findByUsernameIgnoreCase("atleta_teste")).thenReturn(atleta);
        when(tipoContaService.verificarTipoConta(atleta, TipoConta.ATLETA)).thenReturn(true);
        when(avaliacaoRepository.findFirstByAtletaAndOlheiroOrderByIdAsc(atleta, olheiro)).thenReturn(Optional.of(existente));
        when(avaliacaoRepository.save(existente)).thenReturn(existente);

        Avaliacao resultado = avaliacaoService.avaliar(olheiro, "atleta_teste", 9.0, "evoluiu");

        assertSame(existente, resultado);
        assertEquals(9.0, resultado.getNota());
        assertEquals("evoluiu", resultado.getComentario());
    }

    @Test
    @DisplayName("Corrida: se outra requisição criou a avaliação antes, relê e atualiza a dela (T26)")
    void corridaNoInsertReleEAtualiza() {
        Avaliacao criadaPelaOutra = new Avaliacao(atleta, olheiro, 6.0, "outra requisição", null);
        when(usuarioRepository.findByUsernameIgnoreCase("atleta_teste")).thenReturn(atleta);
        when(tipoContaService.verificarTipoConta(atleta, TipoConta.ATLETA)).thenReturn(true);
        // 1ª leitura: ainda não existe; 2ª leitura (depois do erro do índice único): existe
        when(avaliacaoRepository.findFirstByAtletaAndOlheiroOrderByIdAsc(atleta, olheiro))
            .thenReturn(Optional.empty(), Optional.of(criadaPelaOutra));
        when(avaliacaoRepository.save(any(Avaliacao.class)))
            .thenThrow(new DataIntegrityViolationException("uk_avaliacao_atleta_olheiro"))
            .thenAnswer(inv -> inv.getArgument(0));

        Avaliacao resultado = avaliacaoService.avaliar(olheiro, "atleta_teste", 8.0, "segunda");

        assertSame(criadaPelaOutra, resultado);
        assertEquals(8.0, resultado.getNota());
        assertEquals("segunda", resultado.getComentario());
        verify(avaliacaoRepository, times(2)).save(any(Avaliacao.class));
    }

    @Test
    @DisplayName("Conta que não é de atleta não pode ser avaliada (409, nada gravado)")
    void naoAvaliaQuemNaoEAtleta() {
        Usuario outroOlheiro = usuario("outro_olheiro");
        when(usuarioRepository.findByUsernameIgnoreCase("outro_olheiro")).thenReturn(outroOlheiro);
        when(tipoContaService.verificarTipoConta(outroOlheiro, TipoConta.ATLETA)).thenReturn(false);

        assertThrows(ConflictException.class,
            () -> avaliacaoService.avaliar(olheiro, "outro_olheiro", 7.0, null));
        verify(avaliacaoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Ninguém avalia a si mesmo (409, nada gravado)")
    void naoAvaliaASiMesmo() {
        when(usuarioRepository.findByUsernameIgnoreCase("olheiro_teste")).thenReturn(olheiro);

        assertThrows(ConflictException.class,
            () -> avaliacaoService.avaliar(olheiro, "olheiro_teste", 7.0, null));
        verify(avaliacaoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Atleta inexistente devolve 404")
    void atletaInexistente() {
        when(usuarioRepository.findByUsernameIgnoreCase("ninguem")).thenReturn(null);

        assertThrows(ResourceNotFoundException.class,
            () -> avaliacaoService.avaliar(olheiro, "ninguem", 7.0, null));
        verify(avaliacaoRepository, never()).save(any());
    }

    private static Usuario usuario(String username) {
        Usuario u = new Usuario("Teste", "Avaliacao", username + "@scoutplay.test", "senha", java.time.LocalDate.of(2000, 1, 1));
        u.setUsername(username);
        u.setAliasId(UUID.randomUUID());
        return u;
    }
}
