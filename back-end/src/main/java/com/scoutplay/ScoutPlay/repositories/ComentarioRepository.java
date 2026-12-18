package com.scoutplay.ScoutPlay.repositories;

import com.scoutplay.ScoutPlay.models.Comentario;
import com.scoutplay.ScoutPlay.models.Post;
import com.scoutplay.ScoutPlay.models.Usuario;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.ArrayList;
import java.util.UUID;

public interface ComentarioRepository extends JpaRepository<Comentario, Integer> {

    ArrayList<Comentario> findAllByPost(Post post);
    ArrayList<Comentario> findAllByPostAndParentComentarioIsNull(Post post);
    ArrayList<Comentario> findAllByParentComentario(Comentario parent);
    java.util.Optional<Comentario> findByAliasId(UUID aliasId);
    java.util.List<Comentario> findAllByAutor(Usuario autor);

    @Query("SELECT c FROM Comentario c JOIN c.curtidas u WHERE u = :usuario")
    java.util.List<Comentario> findAllCurtidosPor(@Param("usuario") Usuario usuario);
}
