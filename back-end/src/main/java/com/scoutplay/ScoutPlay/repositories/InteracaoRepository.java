package com.scoutplay.ScoutPlay.repositories;

import org.springframework.data.jpa.repository.JpaRepository;

import com.scoutplay.ScoutPlay.models.Interacao;
import com.scoutplay.ScoutPlay.models.Usuario;

import java.util.UUID;

public interface InteracaoRepository extends JpaRepository<Interacao, Integer> {
    void deleteByUsuario(Usuario usuario);
}
