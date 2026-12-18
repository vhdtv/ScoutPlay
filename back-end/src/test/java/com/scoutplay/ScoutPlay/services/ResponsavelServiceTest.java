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

import com.scoutplay.ScoutPlay.api.dto.ConviteResponsavelDTO;
import com.scoutplay.ScoutPlay.exceptions.ConflictException;
import com.scoutplay.ScoutPlay.exceptions.ResourceNotFoundException;
import com.scoutplay.ScoutPlay.models.DetalhePerfil;
import com.scoutplay.ScoutPlay.models.TipoConta;
import com.scoutplay.ScoutPlay.models.Usuario;
import com.scoutplay.ScoutPlay.repositories.DetalhePerfilRepository;
import com.scoutplay.ScoutPlay.repositories.UsuarioRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ResponsavelService - convite de responsável")
class ResponsavelServiceTest {

    @InjectMocks
    private ResponsavelService responsavelService;

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private DetalhePerfilRepository detalhePerfilRepository;
    @Mock
    private DetalhePerfilService detalhePerfilService;
    @Mock
    private TipoContaService tipoContaService;

    private Usuario atleta;
    private Usuario responsavel;
    private Map<String, Object> dadosAtleta;

    @BeforeEach
    void setUp() {
        atleta = new Usuario("Joao", "Menor", "joao@atleta.com", "11111111111", "senha123",
            LocalDate.now().minusYears(14));
        atleta.setUsername("joao_menor");
        atleta.setAliasId(UUID.randomUUID());
        responsavel = new Usuario("Maria", "Mae", "maria@resp.com", "22222222222", "senha123",
            LocalDate.of(1980, 1, 1));
        responsavel.setUsername("maria_mae");
        responsavel.setAliasId(UUID.randomUUID());

        dadosAtleta = new HashMap<>();
        dadosAtleta.put("RESPONSAVEL_PENDENTE", true);
        lenient().when(detalhePerfilRepository.getByUsuario(atleta)).thenReturn(new DetalhePerfil(dadosAtleta, atleta));
        lenient().when(usuarioRepository.findByAliasId(atleta.getAliasId())).thenReturn(Optional.of(atleta));
        lenient().when(usuarioRepository.findByAliasId(responsavel.getAliasId())).thenReturn(Optional.of(responsavel));
        lenient().when(usuarioRepository.findByUsernameIgnoreCase("joao_menor")).thenReturn(atleta);
        lenient().when(usuarioRepository.findByUsernameIgnoreCase("maria_mae")).thenReturn(responsavel);
        lenient().when(tipoContaService.verificarTipoConta(atleta, TipoConta.ATLETA)).thenReturn(true);
        lenient().when(tipoContaService.verificarTipoConta(responsavel, TipoConta.RESPONSAVEL)).thenReturn(true);
    }

    @Test
    @DisplayName("Convite fica pendente e não grava RESPONSAVEL")
    void conviteFicaPendente() {
        ConviteResponsavelDTO convite = responsavelService.convidar(responsavel.getAliasId(), "joao_menor");

        assertEquals(ConviteResponsavelDTO.PENDENTE, convite.status());
        verify(detalhePerfilService).adicionarInformacao(
            "CONVITES_RESPONSAVEL", List.of(responsavel.getAliasId().toString()), atleta);
        verify(detalhePerfilService, never()).adicionarInformacao(anyMap(), any());
    }

    @Test
    @DisplayName("Não convida atleta maior de idade")
    void naoConvidaMaiorDeIdade() {
        Usuario adulto = new Usuario("Ana", "Adulta", "ana@atleta.com", "33333333333", "senha123",
            LocalDate.of(2000, 1, 1));
        when(usuarioRepository.findByUsernameIgnoreCase("ana_adulta")).thenReturn(adulto);
        when(tipoContaService.verificarTipoConta(adulto, TipoConta.ATLETA)).thenReturn(true);

        assertThrows(ConflictException.class,
            () -> responsavelService.convidar(responsavel.getAliasId(), "ana_adulta"));
    }

    @Test
    @DisplayName("Atleta que já tem responsável não recebe convite")
    void naoConvidaQuemJaTemResponsavel() {
        dadosAtleta.put("RESPONSAVEL", UUID.randomUUID().toString());

        assertThrows(ConflictException.class,
            () -> responsavelService.convidar(responsavel.getAliasId(), "joao_menor"));
    }

    @Test
    @DisplayName("Aceite grava o responsável e limpa os convites")
    void aceiteVincula() {
        dadosAtleta.put("CONVITES_RESPONSAVEL", new ArrayList<>(List.of(responsavel.getAliasId().toString())));

        ConviteResponsavelDTO convite = responsavelService.aceitar(atleta.getAliasId(), "maria_mae");

        assertEquals(ConviteResponsavelDTO.ACEITO, convite.status());
        verify(detalhePerfilService).adicionarInformacao(argThat((Map<String, Object> m) ->
            responsavel.getAliasId().toString().equals(m.get("RESPONSAVEL"))
                && Boolean.FALSE.equals(m.get("RESPONSAVEL_PENDENTE"))
                && ((List<?>) m.get("CONVITES_RESPONSAVEL")).isEmpty()), eq(atleta));
    }

    @Test
    @DisplayName("Aceitar sem convite no próprio perfil dá 404 e não vincula")
    void aceitarSemConviteFalha() {
        assertThrows(ResourceNotFoundException.class,
            () -> responsavelService.aceitar(atleta.getAliasId(), "maria_mae"));
        verifyNoInteractions(detalhePerfilService);
    }

    @Test
    @DisplayName("Recusa remove o convite sem vincular")
    void recusaNaoVincula() {
        dadosAtleta.put("CONVITES_RESPONSAVEL", new ArrayList<>(List.of(responsavel.getAliasId().toString())));

        ConviteResponsavelDTO convite = responsavelService.recusar(atleta.getAliasId(), "maria_mae");

        assertEquals(ConviteResponsavelDTO.RECUSADO, convite.status());
        verify(detalhePerfilService).adicionarInformacao("CONVITES_RESPONSAVEL", List.of(), atleta);
        verify(detalhePerfilService, never()).adicionarInformacao(anyMap(), any());
    }

    @Test
    @DisplayName("Responsável cancela o próprio convite pendente")
    void cancelarRemoveConvite() {
        dadosAtleta.put("CONVITES_RESPONSAVEL", new ArrayList<>(List.of(responsavel.getAliasId().toString())));

        ConviteResponsavelDTO convite = responsavelService.cancelarConvite(responsavel.getAliasId(), "joao_menor");

        assertEquals(ConviteResponsavelDTO.CANCELADO, convite.status());
        verify(detalhePerfilService).adicionarInformacao("CONVITES_RESPONSAVEL", List.of(), atleta);
    }

    @Test
    @DisplayName("Cancelar convite inexistente ou de outro responsável dá 404")
    void cancelarConviteAlheioFalha() {
        dadosAtleta.put("CONVITES_RESPONSAVEL", new ArrayList<>(List.of(UUID.randomUUID().toString())));

        assertThrows(ResourceNotFoundException.class,
            () -> responsavelService.cancelarConvite(responsavel.getAliasId(), "joao_menor"));
        verifyNoInteractions(detalhePerfilService);
    }

    @Test
    @DisplayName("Responsável vinculado desfaz o vínculo e o atleta volta a ficar pendente")
    void desvincularPeloResponsavel() {
        dadosAtleta.put("RESPONSAVEL", responsavel.getAliasId().toString());

        ConviteResponsavelDTO resultado = responsavelService.desvincular(responsavel.getAliasId(), "joao_menor");

        assertEquals(ConviteResponsavelDTO.DESVINCULADO, resultado.status());
        verify(detalhePerfilService).removerInformacao("RESPONSAVEL", atleta);
        verify(detalhePerfilService).adicionarInformacao("RESPONSAVEL_PENDENTE", true, atleta);
    }

    @Test
    @DisplayName("Outro usuário não desfaz vínculo alheio (404)")
    void desvincularPorOutroFalha() {
        dadosAtleta.put("RESPONSAVEL", UUID.randomUUID().toString());

        assertThrows(ResourceNotFoundException.class,
            () -> responsavelService.desvincular(responsavel.getAliasId(), "joao_menor"));
        verifyNoInteractions(detalhePerfilService);
    }

    @Test
    @DisplayName("Situação indica NENHUM, PENDENTE ou ACEITO para o responsável logado")
    void situacaoDoResponsavel() {
        assertEquals(ConviteResponsavelDTO.NENHUM,
            responsavelService.situacao(responsavel.getAliasId(), "joao_menor").status());

        dadosAtleta.put("CONVITES_RESPONSAVEL", new ArrayList<>(List.of(responsavel.getAliasId().toString())));
        assertEquals(ConviteResponsavelDTO.PENDENTE,
            responsavelService.situacao(responsavel.getAliasId(), "joao_menor").status());

        dadosAtleta.remove("CONVITES_RESPONSAVEL");
        dadosAtleta.put("RESPONSAVEL", responsavel.getAliasId().toString());
        assertEquals(ConviteResponsavelDTO.ACEITO,
            responsavelService.situacao(responsavel.getAliasId(), "joao_menor").status());
    }
}
