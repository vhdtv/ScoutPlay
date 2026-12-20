package com.scoutplay.ScoutPlay.controllers;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.scoutplay.ScoutPlay.api.dto.AtletaCardDTO;
import com.scoutplay.ScoutPlay.api.dto.AvaliacaoInputDTO;
import com.scoutplay.ScoutPlay.api.dto.AvaliacaoOutputDTO;
import com.scoutplay.ScoutPlay.api.dto.ConviteResponsavelDTO;
import com.scoutplay.ScoutPlay.api.dto.DetalhePerfilOutputDTO;
import com.scoutplay.ScoutPlay.api.dto.ExcluirContaInputDTO;
import com.scoutplay.ScoutPlay.api.dto.ProfileDetailInputDTO;
import com.scoutplay.ScoutPlay.api.dto.PerfilConfigInputDTO;
import com.scoutplay.ScoutPlay.api.dto.ProfileDetailRemoveInputDTO;
import com.scoutplay.ScoutPlay.api.dto.UserInfoInputDTO;
import com.scoutplay.ScoutPlay.api.dto.UserProfileSummary;
import com.scoutplay.ScoutPlay.api.dto.UserSummaryDTO;
import com.scoutplay.ScoutPlay.api.response.ApiResponse;
import com.scoutplay.ScoutPlay.models.Avaliacao;
import com.scoutplay.ScoutPlay.models.DetalhePerfil;
import com.scoutplay.ScoutPlay.models.Usuario;
import com.scoutplay.ScoutPlay.security.CookieAcesso;
import com.scoutplay.ScoutPlay.security.SecurityUtils;
import com.scoutplay.ScoutPlay.services.AvaliacaoService;
import com.scoutplay.ScoutPlay.services.CamposPerfil;
import com.scoutplay.ScoutPlay.services.ExclusaoContaService;
import com.scoutplay.ScoutPlay.services.FileService;
import com.scoutplay.ScoutPlay.services.ResponsavelService;
import com.scoutplay.ScoutPlay.services.UsuarioService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class UserController {
    private final UsuarioService usuarioService;
    private final AvaliacaoService avaliacaoService;
    private final ResponsavelService responsavelService;
    private final ExclusaoContaService exclusaoContaService;
    private final CookieAcesso cookieAcesso;

    @PostMapping("/profile-detail")
    public ResponseEntity<ApiResponse<DetalhePerfilOutputDTO>> registrarNovoDetalhePerfil(@Valid @RequestBody ProfileDetailInputDTO body) {
        UUID aliasId = SecurityUtils.usuarioLogadoId();
        DetalhePerfil registro = this.usuarioService.adicionarInformacao(body.getChave(), body.getValor(), this.usuarioService.buscarPor(aliasId));
        return ResponseEntity.ok(ApiResponse.success(toDetalhePerfilDTO(registro)));
    }

    @DeleteMapping("/profile-detail")
    public ResponseEntity<ApiResponse<DetalhePerfilOutputDTO>> deletarDetalhePerfil(@Valid @RequestBody ProfileDetailRemoveInputDTO body) {
        UUID aliasId = SecurityUtils.usuarioLogadoId();
        DetalhePerfil registro = this.usuarioService.removerInformacao(body.getChave(), this.usuarioService.buscarPor(aliasId));
        return ResponseEntity.ok(ApiResponse.success(toDetalhePerfilDTO(registro)));
    }
    
    @GetMapping("/user")
    public ResponseEntity<ApiResponse<UserProfileSummary>> getUserData(@RequestParam String user) throws IllegalArgumentException {
        UserProfileSummary userData = SecurityUtils.usuarioLogadoIdOpcional()
            .map(aliasId -> usuarioService.buscarDadosPerfil(user, aliasId))
            .orElseGet(() -> usuarioService.buscarDadosPerfil(user));
        return ResponseEntity.ok(ApiResponse.success(userData));
    }

    
    @PostMapping("/user/{username}/seguir")
    public ResponseEntity<ApiResponse<Boolean>> seguir(
            @PathVariable String username) {
        UUID aliasId = SecurityUtils.usuarioLogadoId();
        boolean ok = usuarioService.seguir(aliasId, username);
        return ResponseEntity.ok(ApiResponse.success(ok));
    }

    @DeleteMapping("/user/{username}/seguir")
    public ResponseEntity<ApiResponse<Boolean>> pararDeSeguir(
            @PathVariable String username) {
        UUID aliasId = SecurityUtils.usuarioLogadoId();
        boolean ok = usuarioService.pararDeSeguir(aliasId, username);
        return ResponseEntity.ok(ApiResponse.success(ok));
    }

    @PostMapping(value = "/user/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<UserSummaryDTO>> atualizarFotoPerfil(
            @RequestParam("arquivo") MultipartFile arquivo) {
        UUID aliasId = SecurityUtils.usuarioLogadoId();
        Usuario usuario = usuarioService.buscarPor(aliasId);
        try {
            java.nio.file.Files.createDirectories(java.nio.file.Paths.get("uploads/avatars"));
            String filename = FileService.saveAvatar(arquivo, "uploads/avatars/");
            usuario.setFotoPerfil(filename);
            usuarioService.salvar(usuario);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (java.io.IOException e) {
            return ResponseEntity.internalServerError().body(ApiResponse.error("500", "Erro ao salvar avatar"));
        }
        return ResponseEntity.ok(ApiResponse.success(UserSummaryDTO.builder()
            .nome(usuario.getNome())
            .sobrenome(usuario.getSobrenome())
            .username(usuario.getUsername())
            .iniciais(usuario.getIniciais())
            .fotoPerfil(usuario.getFotoPerfil())
            .build()));
    }

    /** Grava vários campos de detalhe do perfil; cria o registro se o usuário ainda não tiver. */
    @PatchMapping("/user")
    public ResponseEntity<ApiResponse<DetalhePerfilOutputDTO>> atualizarParcialmente(@Valid @RequestBody PerfilConfigInputDTO body) {
        UUID aliasId = SecurityUtils.usuarioLogadoId();
        DetalhePerfil registro = this.usuarioService.atualizarConfiguracoesPerfilParcialmente(body.getConfig(), this.usuarioService.buscarPor(aliasId));
        return ResponseEntity.ok(ApiResponse.success(toDetalhePerfilDTO(registro)));
    }

    /** Nome, sobrenome e username. A foto só muda por {@code POST /api/user/avatar}. */
    @PatchMapping("/user/info")
    public ResponseEntity<ApiResponse<UserProfileSummary>> atualizarInfoPerfil(
            @Valid @RequestBody UserInfoInputDTO body) {
        UUID aliasId = SecurityUtils.usuarioLogadoId();
        UserProfileSummary resultado = usuarioService.atualizarPerfilParcialmente(body, usuarioService.buscarPor(aliasId));
        return ResponseEntity.ok(ApiResponse.success(resultado));
    }

    /**
     * Exclui a conta do usuário logado (LGPD): confirma a senha, anonimiza os dados pessoais,
     * remove perfil, posts, mídias e vínculos, e apaga o cookie de sessão.
     */
    @DeleteMapping("/user")
    public ResponseEntity<ApiResponse<Boolean>> excluirConta(@Valid @RequestBody ExcluirContaInputDTO body) {
        exclusaoContaService.excluir(SecurityUtils.usuarioLogadoId(), body.getSenha());
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, cookieAcesso.remover().toString())
            .body(ApiResponse.success(true, "Conta excluída"));
    }

    /** Saída de detalhes de perfil para o próprio dono: só campos públicos e privados, sem chaves de sistema. */
    private DetalhePerfilOutputDTO toDetalhePerfilDTO(DetalhePerfil registro) {
        return DetalhePerfilOutputDTO.builder()
            .data(CamposPerfil.projetar(registro.getData(), true))
            .id(registro.getAliasId())
            .userId(registro.getUsuario().getAliasId())
            .build();
    }

    // ── Avaliações ────────────────────────────────────────────────────────────

    @PostMapping("/user/{username}/avaliar")
    @PreAuthorize("hasRole('OLHEIRO')")
    public ResponseEntity<ApiResponse<AvaliacaoOutputDTO>> avaliarAtleta(
            @PathVariable String username,
            @Valid @RequestBody AvaliacaoInputDTO body) {
        UUID olheiroId = SecurityUtils.usuarioLogadoId();
        Usuario olheiro = usuarioService.buscarPor(olheiroId);
        Avaliacao avaliacao = avaliacaoService.avaliar(olheiro, username, body.getNota(), body.getComentario());
        return ResponseEntity.ok(ApiResponse.success(toAvaliacaoDTO(avaliacao)));
    }

    @GetMapping("/user/{username}/avaliacoes")
    public ResponseEntity<ApiResponse<List<AvaliacaoOutputDTO>>> listarAvaliacoes(
            @PathVariable String username) {
        List<AvaliacaoOutputDTO> lista = avaliacaoService.buscarPorAtleta(username).stream()
            .map(this::toAvaliacaoDTO)
            .collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success(lista));
    }

    private AvaliacaoOutputDTO toAvaliacaoDTO(Avaliacao a) {
        Usuario o = a.getOlheiro();
        return AvaliacaoOutputDTO.builder()
            .id(a.getAliasId())
            .nota(a.getNota())
            .comentario(a.getComentario())
            .criadoEm(a.getCriadoEm())
            .olheiro(UserSummaryDTO.builder()
                .nome(o.getNome())
                .sobrenome(o.getSobrenome())
                .username(o.getUsername())
                .iniciais(o.getIniciais())
                .fotoPerfil(o.getFotoPerfil())
                .build())
            .build();
    }

    // ── Shortlist ─────────────────────────────────────────────────────────────

    @PostMapping("/user/{username}/shortlist")
    @PreAuthorize("hasRole('OLHEIRO')")
    public ResponseEntity<ApiResponse<Void>> adicionarShortlist(
            @PathVariable String username) {
        UUID olheiroId = SecurityUtils.usuarioLogadoId();
        usuarioService.adicionarAShortlist(olheiroId, username);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @DeleteMapping("/user/{username}/shortlist")
    @PreAuthorize("hasRole('OLHEIRO')")
    public ResponseEntity<ApiResponse<Void>> removerShortlist(
            @PathVariable String username) {
        UUID olheiroId = SecurityUtils.usuarioLogadoId();
        usuarioService.removerDaShortlist(olheiroId, username);
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    @GetMapping("/shortlist")
    @PreAuthorize("hasRole('OLHEIRO')")
    public ResponseEntity<ApiResponse<List<AtletaCardDTO>>> obterShortlist() {
        UUID olheiroId = SecurityUtils.usuarioLogadoId();
        return ResponseEntity.ok(ApiResponse.success(usuarioService.obterShortlist(olheiroId)));
    }

    // ── Responsável por convite (D3) ──────────────────────────────────────────

    /** Responsável convida um atleta menor; o vínculo só vale depois que o atleta aceitar. */
    @PostMapping("/user/{username}/responsavel")
    @PreAuthorize("hasRole('RESPONSAVEL')")
    public ResponseEntity<ApiResponse<ConviteResponsavelDTO>> convidarAtleta(
            @PathVariable String username) {
        UUID responsavelId = SecurityUtils.usuarioLogadoId();
        return ResponseEntity.ok(ApiResponse.success(responsavelService.convidar(responsavelId, username)));
    }

    /** Situação do responsável logado com o atleta: NENHUM, PENDENTE ou ACEITO. */
    @GetMapping("/user/{username}/responsavel")
    @PreAuthorize("hasRole('RESPONSAVEL')")
    public ResponseEntity<ApiResponse<ConviteResponsavelDTO>> situacaoResponsavel(
            @PathVariable String username) {
        UUID responsavelId = SecurityUtils.usuarioLogadoId();
        return ResponseEntity.ok(ApiResponse.success(responsavelService.situacao(responsavelId, username)));
    }

    /** Responsável retira o próprio convite pendente. */
    @DeleteMapping("/user/{username}/responsavel/convite")
    @PreAuthorize("hasRole('RESPONSAVEL')")
    public ResponseEntity<ApiResponse<ConviteResponsavelDTO>> cancelarConviteResponsavel(
            @PathVariable String username) {
        UUID responsavelId = SecurityUtils.usuarioLogadoId();
        return ResponseEntity.ok(ApiResponse.success(responsavelService.cancelarConvite(responsavelId, username)));
    }

    /** Responsável vinculado desfaz o vínculo; o atleta não remove o responsável sozinho. */
    @DeleteMapping("/user/{username}/responsavel")
    @PreAuthorize("hasRole('RESPONSAVEL')")
    public ResponseEntity<ApiResponse<ConviteResponsavelDTO>> desvincularResponsavel(
            @PathVariable String username) {
        UUID responsavelId = SecurityUtils.usuarioLogadoId();
        return ResponseEntity.ok(ApiResponse.success(responsavelService.desvincular(responsavelId, username)));
    }

    @GetMapping("/convites-responsavel")
    @PreAuthorize("hasRole('ATLETA')")
    public ResponseEntity<ApiResponse<List<ConviteResponsavelDTO>>> listarConvitesResponsavel() {
        UUID atletaId = SecurityUtils.usuarioLogadoId();
        return ResponseEntity.ok(ApiResponse.success(responsavelService.listarConvites(atletaId)));
    }

    @PostMapping("/convites-responsavel/{responsavelUsername}/aceitar")
    @PreAuthorize("hasRole('ATLETA')")
    public ResponseEntity<ApiResponse<ConviteResponsavelDTO>> aceitarConviteResponsavel(
            @PathVariable String responsavelUsername) {
        UUID atletaId = SecurityUtils.usuarioLogadoId();
        return ResponseEntity.ok(ApiResponse.success(responsavelService.aceitar(atletaId, responsavelUsername)));
    }

    @PostMapping("/convites-responsavel/{responsavelUsername}/recusar")
    @PreAuthorize("hasRole('ATLETA')")
    public ResponseEntity<ApiResponse<ConviteResponsavelDTO>> recusarConviteResponsavel(
            @PathVariable String responsavelUsername) {
        UUID atletaId = SecurityUtils.usuarioLogadoId();
        return ResponseEntity.ok(ApiResponse.success(responsavelService.recusar(atletaId, responsavelUsername)));
    }

    // ── Busca de atletas ──────────────────────────────────────────────────────

    @GetMapping("/atletas")
    public ResponseEntity<ApiResponse<List<AtletaCardDTO>>> buscarAtletas(
            @RequestParam(required = false) String posicao,
            @RequestParam(required = false) String peDominante,
            @RequestParam(required = false) String nome,
            @RequestParam(defaultValue = "0") int page) {
        // Rota pública; responsável logado recebe também a situação do convite em cada card.
        UUID responsavelId = SecurityUtils.hasUserType("RESPONSAVEL")
            ? SecurityUtils.usuarioLogadoIdOpcional().orElse(null)
            : null;
        return ResponseEntity.ok(ApiResponse.success(
            usuarioService.buscarAtletas(posicao, peDominante, nome, page, responsavelId)));
    }

}
