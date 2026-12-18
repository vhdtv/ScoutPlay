package com.scoutplay.ScoutPlay.services;

import java.util.Collections;
import java.util.List;

import org.springframework.stereotype.Service;

import com.scoutplay.ScoutPlay.exceptions.ConflictException;
import com.scoutplay.ScoutPlay.exceptions.ResourceNotFoundException;
import com.scoutplay.ScoutPlay.models.Avaliacao;
import com.scoutplay.ScoutPlay.models.TipoConta;
import com.scoutplay.ScoutPlay.models.Usuario;
import com.scoutplay.ScoutPlay.repositories.AvaliacaoRepository;
import com.scoutplay.ScoutPlay.repositories.UsuarioRepository;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AvaliacaoService {

    private final AvaliacaoRepository avaliacaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final TipoContaService tipoContaService;

    /**
     * Avalia um atleta. Cada olheiro tem no máximo uma avaliação por atleta (D6):
     * avaliar de novo atualiza a nota e o comentário da avaliação existente.
     */
    @Transactional
    public Avaliacao avaliar(Usuario olheiro, String atletaUsername, Double nota, String comentario) {
        Usuario atleta = usuarioRepository.findByUsernameIgnoreCase(atletaUsername);
        if (atleta == null) throw new ResourceNotFoundException("Atleta não encontrado");
        if (atleta.ehOMesmoQue(olheiro)) {
            throw new ConflictException("Você não pode avaliar a si mesmo");
        }
        if (!tipoContaService.verificarTipoConta(atleta, TipoConta.ATLETA)) {
            throw new ConflictException("Só é possível avaliar contas de atleta");
        }

        Avaliacao avaliacao = avaliacaoRepository.findFirstByAtletaAndOlheiroOrderByIdAsc(atleta, olheiro)
            .orElseGet(() -> new Avaliacao(atleta, olheiro, nota, comentario, null));
        avaliacao.setNota(nota);
        avaliacao.setComentario(comentario);
        return avaliacaoRepository.save(avaliacao);
    }

    public List<Avaliacao> buscarPorAtleta(String atletaUsername) {
        Usuario atleta = usuarioRepository.findByUsernameIgnoreCase(atletaUsername);
        if (atleta == null) return Collections.emptyList();
        return avaliacaoRepository.findByAtleta(atleta);
    }
}
