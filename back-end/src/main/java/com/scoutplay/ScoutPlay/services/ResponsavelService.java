package com.scoutplay.ScoutPlay.services;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.scoutplay.ScoutPlay.api.dto.ConviteResponsavelDTO;
import com.scoutplay.ScoutPlay.api.dto.UserSummaryDTO;
import com.scoutplay.ScoutPlay.exceptions.ConflictException;
import com.scoutplay.ScoutPlay.exceptions.ResourceNotFoundException;
import com.scoutplay.ScoutPlay.models.DetalhePerfil;
import com.scoutplay.ScoutPlay.models.TipoConta;
import com.scoutplay.ScoutPlay.models.Usuario;
import com.scoutplay.ScoutPlay.repositories.DetalhePerfilRepository;
import com.scoutplay.ScoutPlay.repositories.UsuarioRepository;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

/**
 * Vínculo responsável ↔ atleta menor por convite (decisão D3 do plano).
 *
 * <ol>
 *   <li>O responsável convida o atleta: o id do responsável entra na lista
 *       {@code CONVITES_RESPONSAVEL} do perfil do atleta (convite pendente).</li>
 *   <li>O próprio atleta aceita ou recusa. Só o aceite grava {@code RESPONSAVEL}.</li>
 *   <li>O responsável pode cancelar o convite pendente ou desfazer o vínculo. O atleta não
 *       remove o responsável sozinho, para não burlar a supervisão (T7b).</li>
 * </ol>
 * As chaves ficam no {@code DetalhePerfil} do atleta (sem tabela nova) e são de sistema:
 * o usuário não grava nem vê essas chaves pelas rotas de perfil (ver {@link CamposPerfil}).
 */
@Service
@RequiredArgsConstructor
public class ResponsavelService {

    static final String CHAVE_RESPONSAVEL = "RESPONSAVEL";
    static final String CHAVE_PENDENTE = "RESPONSAVEL_PENDENTE";
    static final String CHAVE_CONVITES = "CONVITES_RESPONSAVEL";

    private final UsuarioRepository usuarioRepository;
    private final DetalhePerfilRepository detalhePerfilRepository;
    private final DetalhePerfilService detalhePerfilService;
    private final TipoContaService tipoContaService;

    /** Responsável logado convida o atleta {@code atletaUsername}. O convite fica pendente. */
    @Transactional
    public ConviteResponsavelDTO convidar(UUID responsavelId, String atletaUsername) {
        Usuario responsavel = buscarUsuario(responsavelId);
        Usuario atleta = buscarUsuario(atletaUsername);
        if (!tipoContaService.verificarTipoConta(responsavel, TipoConta.RESPONSAVEL)) {
            throw new ConflictException("A conta autenticada não é de responsável");
        }
        validarAtletaMenor(atleta);

        Map<String, Object> dados = dadosDoPerfil(atleta);
        if (dados.get(CHAVE_RESPONSAVEL) != null) {
            throw new ConflictException("O atleta já possui responsável vinculado");
        }
        List<String> convites = convitesPendentes(dados);
        String idResponsavel = responsavel.getAliasId().toString();
        if (!convites.contains(idResponsavel)) {
            convites.add(idResponsavel);
            detalhePerfilService.adicionarInformacao(CHAVE_CONVITES, convites, atleta);
        }
        return new ConviteResponsavelDTO(resumo(responsavel), atleta.getUsername(), ConviteResponsavelDTO.PENDENTE);
    }

    /** Convites pendentes do atleta logado. */
    @Transactional
    public List<ConviteResponsavelDTO> listarConvites(UUID atletaId) {
        Usuario atleta = buscarUsuario(atletaId);
        List<ConviteResponsavelDTO> resultado = new ArrayList<>();
        for (String idResponsavel : convitesPendentes(dadosDoPerfil(atleta))) {
            usuarioRepository.findByAliasId(UUID.fromString(idResponsavel)).ifPresent(responsavel ->
                resultado.add(new ConviteResponsavelDTO(
                    resumo(responsavel), atleta.getUsername(), ConviteResponsavelDTO.PENDENTE)));
        }
        return resultado;
    }

    /**
     * Atleta logado aceita o convite de {@code responsavelUsername}. Só convites que estão no
     * perfil do próprio atleta podem ser aceitos; os demais convites pendentes são descartados.
     */
    @Transactional
    public ConviteResponsavelDTO aceitar(UUID atletaId, String responsavelUsername) {
        Usuario atleta = buscarUsuario(atletaId);
        Usuario responsavel = buscarUsuario(responsavelUsername);
        Map<String, Object> dados = dadosDoPerfil(atleta);
        exigirConvite(dados, responsavel);
        validarAtletaMenor(atleta);
        if (dados.get(CHAVE_RESPONSAVEL) != null) {
            throw new ConflictException("O atleta já possui responsável vinculado");
        }

        Map<String, Object> vinculo = new HashMap<>();
        vinculo.put(CHAVE_RESPONSAVEL, responsavel.getAliasId().toString());
        vinculo.put(CHAVE_PENDENTE, false);
        vinculo.put(CHAVE_CONVITES, new ArrayList<String>());
        detalhePerfilService.adicionarInformacao(vinculo, atleta);
        return new ConviteResponsavelDTO(resumo(responsavel), atleta.getUsername(), ConviteResponsavelDTO.ACEITO);
    }

    /** Atleta logado recusa o convite de {@code responsavelUsername}. Nenhum vínculo é criado. */
    @Transactional
    public ConviteResponsavelDTO recusar(UUID atletaId, String responsavelUsername) {
        Usuario atleta = buscarUsuario(atletaId);
        Usuario responsavel = buscarUsuario(responsavelUsername);
        Map<String, Object> dados = dadosDoPerfil(atleta);
        exigirConvite(dados, responsavel);

        List<String> convites = convitesPendentes(dados);
        convites.remove(responsavel.getAliasId().toString());
        detalhePerfilService.adicionarInformacao(CHAVE_CONVITES, convites, atleta);
        return new ConviteResponsavelDTO(resumo(responsavel), atleta.getUsername(), ConviteResponsavelDTO.RECUSADO);
    }

    /**
     * Situação do responsável logado com o atleta: {@code ACEITO} se é o responsável vinculado,
     * {@code PENDENTE} se há convite dele aguardando resposta, {@code NENHUM} caso contrário.
     */
    @Transactional
    public ConviteResponsavelDTO situacao(UUID responsavelId, String atletaUsername) {
        Usuario responsavel = buscarUsuario(responsavelId);
        Usuario atleta = buscarUsuario(atletaUsername);
        String status = situacaoNoPerfil(responsavel.getAliasId(), dadosDoPerfil(atleta));
        return new ConviteResponsavelDTO(resumo(responsavel), atleta.getUsername(), status);
    }

    /**
     * Mesma regra de {@link #situacao}, a partir dos dados de perfil do atleta já carregados.
     * Usado pela busca de atletas para não fazer uma requisição por card (T26).
     */
    static String situacaoNoPerfil(UUID responsavelId, Map<String, Object> dados) {
        String idResponsavel = responsavelId.toString();
        if (idResponsavel.equals(String.valueOf(dados.get(CHAVE_RESPONSAVEL)))) {
            return ConviteResponsavelDTO.ACEITO;
        }
        if (convitesPendentes(dados).contains(idResponsavel)) {
            return ConviteResponsavelDTO.PENDENTE;
        }
        return ConviteResponsavelDTO.NENHUM;
    }

    /** Responsável logado retira o próprio convite pendente para o atleta. */
    @Transactional
    public ConviteResponsavelDTO cancelarConvite(UUID responsavelId, String atletaUsername) {
        Usuario responsavel = buscarUsuario(responsavelId);
        Usuario atleta = buscarUsuario(atletaUsername);
        Map<String, Object> dados = dadosDoPerfil(atleta);
        exigirConvite(dados, responsavel);

        List<String> convites = convitesPendentes(dados);
        convites.remove(responsavel.getAliasId().toString());
        detalhePerfilService.adicionarInformacao(CHAVE_CONVITES, convites, atleta);
        return new ConviteResponsavelDTO(resumo(responsavel), atleta.getUsername(), ConviteResponsavelDTO.CANCELADO);
    }

    /**
     * Responsável logado encerra o vínculo com o atleta. Só o responsável vinculado pode fazer
     * isso; para qualquer outro usuário o vínculo "não existe" (404). O atleta volta a aceitar
     * novos convites.
     */
    @Transactional
    public ConviteResponsavelDTO desvincular(UUID responsavelId, String atletaUsername) {
        Usuario responsavel = buscarUsuario(responsavelId);
        Usuario atleta = buscarUsuario(atletaUsername);
        Map<String, Object> dados = dadosDoPerfil(atleta);
        if (!responsavel.getAliasId().toString().equals(String.valueOf(dados.get(CHAVE_RESPONSAVEL)))) {
            throw new ResourceNotFoundException("Vínculo não encontrado");
        }

        detalhePerfilService.removerInformacao(CHAVE_RESPONSAVEL, atleta);
        detalhePerfilService.adicionarInformacao(CHAVE_PENDENTE, true, atleta);
        return new ConviteResponsavelDTO(resumo(responsavel), atleta.getUsername(), ConviteResponsavelDTO.DESVINCULADO);
    }

    private void exigirConvite(Map<String, Object> dados, Usuario responsavel) {
        if (!convitesPendentes(dados).contains(responsavel.getAliasId().toString())) {
            throw new ResourceNotFoundException("Convite não encontrado");
        }
    }

    private void validarAtletaMenor(Usuario atleta) {
        if (!tipoContaService.verificarTipoConta(atleta, TipoConta.ATLETA)) {
            throw new ConflictException("A conta informada não é de atleta");
        }
        Integer idade = atleta.obterIdade();
        if (idade == null || idade >= 18) {
            throw new ConflictException("Vínculo de responsável é permitido somente para atleta menor de idade");
        }
    }

    private Map<String, Object> dadosDoPerfil(Usuario usuario) {
        DetalhePerfil detalhe = detalhePerfilRepository.getByUsuario(usuario);
        if (detalhe == null || detalhe.getData() == null) {
            return Map.of();
        }
        return detalhe.getData();
    }

    /** Cópia mutável da lista de convites (o JSON guarda uma lista de ids de responsáveis). */
    private static List<String> convitesPendentes(Map<String, Object> dados) {
        List<String> convites = new ArrayList<>();
        if (dados.get(CHAVE_CONVITES) instanceof List<?> lista) {
            lista.stream().filter(Objects::nonNull).map(Object::toString).forEach(convites::add);
        }
        return convites;
    }

    private Usuario buscarUsuario(UUID aliasId) {
        return usuarioRepository.findByAliasId(aliasId)
            .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));
    }

    private Usuario buscarUsuario(String username) {
        Usuario usuario = usuarioRepository.findByUsernameIgnoreCase(username);
        if (usuario == null) {
            throw new ResourceNotFoundException("Usuário não encontrado");
        }
        return usuario;
    }

    private UserSummaryDTO resumo(Usuario usuario) {
        return UserSummaryDTO.builder()
            .nome(usuario.getNome())
            .sobrenome(usuario.getSobrenome())
            .username(usuario.getUsername())
            .iniciais(usuario.getIniciais())
            .fotoPerfil(usuario.getFotoPerfil())
            .build();
    }
}
