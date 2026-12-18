package com.scoutplay.ScoutPlay.services;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.scoutplay.ScoutPlay.exceptions.ResourceNotFoundException;
import com.scoutplay.ScoutPlay.models.Comentario;
import com.scoutplay.ScoutPlay.models.DetalhePerfil;
import com.scoutplay.ScoutPlay.models.Usuario;
import com.scoutplay.ScoutPlay.repositories.AvaliacaoRepository;
import com.scoutplay.ScoutPlay.repositories.ComentarioRepository;
import com.scoutplay.ScoutPlay.repositories.DetalhePerfilRepository;
import com.scoutplay.ScoutPlay.repositories.InteracaoRepository;
import com.scoutplay.ScoutPlay.repositories.PasswordResetTokenRepository;
import com.scoutplay.ScoutPlay.repositories.PostRepository;
import com.scoutplay.ScoutPlay.repositories.SeguidorRepository;
import com.scoutplay.ScoutPlay.repositories.UsuarioRepository;
import com.scoutplay.ScoutPlay.repositories.VideoAtletaRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ExclusaoContaService - exclusão de conta")
class ExclusaoContaServiceTest {

    @InjectMocks
    private ExclusaoContaService exclusaoContaService;

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private DetalhePerfilRepository detalhePerfilRepository;
    @Mock private PostRepository postRepository;
    @Mock private ComentarioRepository comentarioRepository;
    @Mock private SeguidorRepository seguidorRepository;
    @Mock private AvaliacaoRepository avaliacaoRepository;
    @Mock private VideoAtletaRepository videoAtletaRepository;
    @Mock private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock private InteracaoRepository interacaoRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private Usuario usuario;
    private UUID idOriginal;

    @BeforeEach
    void setUp() {
        usuario = new Usuario("Joao", "Silva", "joao@atleta.com", "11111111111", "hash", LocalDate.of(2000, 1, 1));
        usuario.setUsername("joao_silva");
        usuario.setTelefone("31999999999");
        usuario.setAtivo(true);
        idOriginal = UUID.randomUUID();
        usuario.setAliasId(idOriginal);
        lenient().when(usuarioRepository.findByAliasId(idOriginal)).thenReturn(Optional.of(usuario));
    }

    @Test
    @DisplayName("senha errada não altera nada")
    void senhaErradaNaoExclui() {
        when(passwordEncoder.matches("errada", "hash")).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> exclusaoContaService.excluir(idOriginal, "errada"));

        assertEquals("joao@atleta.com", usuario.getEmail());
        assertTrue(usuario.isAtivo());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("conta já excluída (inativa) devolve 404")
    void contaInativaNaoEncontrada() {
        usuario.setAtivo(false);
        assertThrows(ResourceNotFoundException.class, () -> exclusaoContaService.excluir(idOriginal, "certa"));
    }

    @Test
    @DisplayName("anonimiza dados pessoais, troca o aliasId e limpa referências em outros perfis")
    void excluiEAnonimiza() {
        when(passwordEncoder.matches("certa", "hash")).thenReturn(true);
        when(passwordEncoder.encode(anyString())).thenReturn("hash-inutilizavel");

        Comentario comentario = new Comentario();
        comentario.setTexto("meu telefone é 9999");
        when(comentarioRepository.findAllByAutor(usuario)).thenReturn(List.of(comentario));

        Usuario atleta = new Usuario("Ana", "Menor", "ana@x.com", "senha", LocalDate.now().minusYears(13));
        Map<String, Object> dadosAtleta = new HashMap<>();
        dadosAtleta.put(ResponsavelService.CHAVE_RESPONSAVEL, idOriginal.toString());
        Usuario olheiro = new Usuario("Rui", "Olheiro", "rui@x.com", "senha", LocalDate.of(1980, 1, 1));
        Map<String, Object> dadosOlheiro = new HashMap<>();
        dadosOlheiro.put("shortlist", new ArrayList<>(List.of("joao_silva", "outro")));
        DetalhePerfil perfilProprio = new DetalhePerfil(new HashMap<>(Map.of("cep", "30000000")), usuario);
        when(detalhePerfilRepository.findAll()).thenReturn(List.of(
            new DetalhePerfil(dadosAtleta, atleta), new DetalhePerfil(dadosOlheiro, olheiro)));
        when(detalhePerfilRepository.getByUsuario(usuario)).thenReturn(perfilProprio);

        exclusaoContaService.excluir(idOriginal, "certa");

        assertFalse(usuario.isAtivo());
        assertNotEquals(idOriginal, usuario.getAliasId());
        assertNotEquals("joao_silva", usuario.getUsername());
        assertNotEquals("joao@atleta.com", usuario.getEmail());
        assertNull(usuario.getCpf());
        assertNull(usuario.getTelefone());
        assertNull(usuario.getDataNascimento());
        assertEquals("hash-inutilizavel", usuario.getSenha());
        assertEquals(ExclusaoContaService.TEXTO_COMENTARIO_REMOVIDO, comentario.getTexto());

        assertFalse(dadosAtleta.containsKey(ResponsavelService.CHAVE_RESPONSAVEL));
        assertEquals(true, dadosAtleta.get(ResponsavelService.CHAVE_PENDENTE));
        assertEquals(List.of("outro"), dadosOlheiro.get("shortlist"));

        verify(detalhePerfilRepository).delete(perfilProprio);
        verify(seguidorRepository).deleteBySeguidorOrSeguido(usuario, usuario);
        verify(passwordResetTokenRepository).deleteByUsuario(usuario);
        verify(usuarioRepository).save(usuario);
    }
}
