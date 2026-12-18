package com.scoutplay.ScoutPlay.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.scoutplay.ScoutPlay.exceptions.ResourceNotFoundException;
import com.scoutplay.ScoutPlay.models.Comentario;
import com.scoutplay.ScoutPlay.models.DetalhePerfil;
import com.scoutplay.ScoutPlay.models.Post;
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

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

/**
 * Exclusão de conta pelo próprio usuário (T9, LGPD).
 *
 * <p>A linha de {@code t_usuario} não é apagada: avaliações e comentários feitos pela conta
 * apontam para ela. Em vez disso os dados pessoais são anonimizados ({@link Usuario#anonimizar})
 * e tudo o que é do usuário é removido:
 * <ul>
 *   <li>perfil ({@code DetalhePerfil}), seguidores/seguindo, curtidas, vídeos, tokens de senha;</li>
 *   <li>avaliações recebidas (atleta) — avaliações escritas por um olheiro ficam, sem o nome dele;</li>
 *   <li>posts são desativados e os arquivos de mídia/avatar apagados do disco após o commit;</li>
 *   <li>comentários ficam como "[comentário removido]" para não quebrar as respostas;</li>
 *   <li>vínculos de responsável, convites e shortlists que citam a conta em outros perfis.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class ExclusaoContaService {

    static final String TEXTO_COMENTARIO_REMOVIDO = "[comentário removido]";

    private final UsuarioRepository usuarioRepository;
    private final DetalhePerfilRepository detalhePerfilRepository;
    private final PostRepository postRepository;
    private final ComentarioRepository comentarioRepository;
    private final SeguidorRepository seguidorRepository;
    private final AvaliacaoRepository avaliacaoRepository;
    private final VideoAtletaRepository videoAtletaRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final InteracaoRepository interacaoRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void excluir(UUID usuarioId, String senhaInformada) {
        Usuario usuario = usuarioRepository.findByAliasId(usuarioId)
            .filter(Usuario::isAtivo)
            .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));
        if (!passwordEncoder.matches(senhaInformada, usuario.getSenha())) {
            throw new IllegalArgumentException("Senha incorreta");
        }

        List<String> midiasParaApagar = new ArrayList<>();
        String avatarParaApagar = usuario.getFotoPerfil();
        String idAntigo = usuario.getAliasId().toString();
        String usernameAntigo = usuario.getUsername();

        desativarPosts(usuario, midiasParaApagar);
        anonimizarComentarios(usuario);
        removerReferenciasEmOutrosPerfis(idAntigo, usernameAntigo);
        removerPerfil(usuario);

        avaliacaoRepository.deleteAll(avaliacaoRepository.findByAtleta(usuario));
        videoAtletaRepository.deleteAll(videoAtletaRepository.findAllByUsuario(usuario));
        seguidorRepository.deleteBySeguidorOrSeguido(usuario, usuario);
        passwordResetTokenRepository.deleteByUsuario(usuario);
        interacaoRepository.deleteByUsuario(usuario);

        String novoUsername = "excluido_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        usuario.anonimizar(novoUsername, passwordEncoder.encode(UUID.randomUUID().toString()));
        usuarioRepository.save(usuario);

        apagarArquivosDepoisDoCommit(midiasParaApagar, avatarParaApagar);
    }

    private void desativarPosts(Usuario usuario, List<String> midiasParaApagar) {
        for (Post post : postRepository.findAllByAutor(usuario)) {
            post.setAtivo(false);
            post.setTitulo(null);
            post.setDescricao(null);
            if (post.getCaminhoArquivo() != null) midiasParaApagar.add(post.getCaminhoArquivo());
        }
    }

    private void anonimizarComentarios(Usuario usuario) {
        for (Comentario comentario : comentarioRepository.findAllByAutor(usuario)) {
            comentario.setTexto(TEXTO_COMENTARIO_REMOVIDO);
        }
        for (Comentario comentario : comentarioRepository.findAllCurtidosPor(usuario)) {
            comentario.getCurtidas().remove(usuario);
        }
    }

    private void removerPerfil(Usuario usuario) {
        DetalhePerfil detalhe = detalhePerfilRepository.getByUsuario(usuario);
        if (detalhe != null) {
            usuario.getDetalhePerfil().remove(detalhe);
            detalhePerfilRepository.delete(detalhe);
        }
    }

    /**
     * Tira a conta excluída dos perfis de outros usuários: vínculo e convites de responsável
     * (no perfil do atleta) e shortlist de olheiros (que guarda usernames, e o username antigo
     * fica livre para outra pessoa).
     */
    private void removerReferenciasEmOutrosPerfis(String idAntigo, String usernameAntigo) {
        for (DetalhePerfil detalhe : detalhePerfilRepository.findAll()) {
            Map<String, Object> dados = detalhe.getData();
            if (dados == null) continue;

            // Atleta cujo responsável excluiu a conta volta a precisar de responsável.
            if (idAntigo.equals(String.valueOf(dados.get(ResponsavelService.CHAVE_RESPONSAVEL)))) {
                dados.remove(ResponsavelService.CHAVE_RESPONSAVEL);
                dados.put(ResponsavelService.CHAVE_PENDENTE, true);
            }
            List<String> convites = semItem(dados.get(ResponsavelService.CHAVE_CONVITES), idAntigo);
            if (convites != null) dados.put(ResponsavelService.CHAVE_CONVITES, convites);
            List<String> shortlist = semItem(dados.get("shortlist"), usernameAntigo);
            if (shortlist != null) dados.put("shortlist", shortlist);
        }
    }

    /** Devolve a lista sem {@code item}, ou {@code null} se ela não contém o item (nada a alterar). */
    private static List<String> semItem(Object valor, String item) {
        if (!(valor instanceof List<?> lista)) return null;
        List<String> resultado = new ArrayList<>();
        boolean encontrou = false;
        for (Object elemento : lista) {
            if (elemento == null) continue;
            if (item.equalsIgnoreCase(elemento.toString())) encontrou = true;
            else resultado.add(elemento.toString());
        }
        return encontrou ? resultado : null;
    }

    /** Arquivos só saem do disco depois do commit, para não sumirem se a exclusão falhar. */
    private void apagarArquivosDepoisDoCommit(List<String> midias, String avatar) {
        Runnable apagar = () -> {
            midias.forEach(midia -> FileService.deleteIfExists(midia, "uploads/media/"));
            FileService.deleteIfExists(avatar, "uploads/avatars/");
        };
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            apagar.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                apagar.run();
            }
        });
    }
}
