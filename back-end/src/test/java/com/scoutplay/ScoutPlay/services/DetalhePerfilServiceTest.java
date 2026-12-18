package com.scoutplay.ScoutPlay.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.scoutplay.ScoutPlay.models.DetalhePerfil;
import com.scoutplay.ScoutPlay.models.Usuario;
import com.scoutplay.ScoutPlay.repositories.DetalhePerfilRepository;

@ExtendWith(MockitoExtension.class)
class DetalhePerfilServiceTest {

    @Mock
    private DetalhePerfilRepository detalhePerfilRepository;

    @InjectMocks
    private DetalhePerfilService detalhePerfilService;

    @Test
    @DisplayName("Cria o registro de detalhes quando o usuário ainda não tem, com mapa mutável")
    void criaDetalhesQuandoAusentes() {
        Usuario usuario = org.mockito.Mockito.mock(Usuario.class);
        when(detalhePerfilRepository.getByUsuario(usuario)).thenReturn(null);
        when(detalhePerfilRepository.save(any(DetalhePerfil.class))).thenAnswer(inv -> inv.getArgument(0));

        DetalhePerfil criado = detalhePerfilService.adicionarInformacao(Map.of("posicao", "Volante"), usuario);
        criado.getData().put("bio", "ok"); // Map.of seria imutável

        assertEquals("Volante", criado.getData().get("posicao"));
        assertEquals("ok", criado.getData().get("bio"));
    }

    @Test
    @DisplayName("Mescla campos no registro existente")
    void mesclaNoRegistroExistente() {
        Usuario usuario = org.mockito.Mockito.mock(Usuario.class);
        DetalhePerfil existente = new DetalhePerfil(new java.util.HashMap<>(Map.of("cep", "30100000")), usuario);
        when(detalhePerfilRepository.getByUsuario(usuario)).thenReturn(existente);

        DetalhePerfil resultado = detalhePerfilService.adicionarInformacao(Map.of("posicao", "Volante"), usuario);

        assertEquals(Map.of("cep", "30100000", "posicao", "Volante"), resultado.getData());
    }
}
