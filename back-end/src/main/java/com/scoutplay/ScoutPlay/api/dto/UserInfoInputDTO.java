package com.scoutplay.ScoutPlay.api.dto;

import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Corpo de {@code PATCH /api/user/info}. Campo ausente (null) não é alterado.
 * A foto de perfil não entra aqui: só muda pelo upload em {@code POST /api/user/avatar}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserInfoInputDTO {
    private static final String NAO_VAZIO = ".*\\S.*";

    @Size(max = 80, message = "O nome aceita no máximo 80 caracteres")
    @Pattern(regexp = NAO_VAZIO, message = "O nome não pode ficar em branco")
    private String nome;

    @Size(max = 80, message = "O sobrenome aceita no máximo 80 caracteres")
    @Pattern(regexp = NAO_VAZIO, message = "O sobrenome não pode ficar em branco")
    private String sobrenome;

    @Size(max = 80, message = "O nome de usuário aceita no máximo 80 caracteres")
    @Pattern(regexp = NAO_VAZIO, message = "O nome de usuário não pode ficar em branco")
    private String username;

    /** Recebido só para recusar com 400: a foto muda apenas pelo upload. */
    @Null(message = "A foto de perfil só pode ser alterada pelo envio de arquivo (POST /api/user/avatar)")
    private String fotoPerfil;
}
