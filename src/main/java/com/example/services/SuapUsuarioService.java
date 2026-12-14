package com.example.services;

import java.util.List;
import java.util.ArrayList;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;

import com.example.models.Usuario;
import com.example.models.Papel;
import com.example.repositories.UsuarioRepository;
import com.example.repositories.PapelRepository;

@Service
public class SuapUsuarioService {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PapelRepository papelRepository;

    @Transactional
    public Usuario salvarUsuario(OAuth2User usuarioSuap) {

        String matricula = usuarioSuap.getAttribute("identificacao");
        String nome = usuarioSuap.getAttribute("nome");
        String email = usuarioSuap.getAttribute("email");
        String tipoUsuario = usuarioSuap.getAttribute("tipo_usuario");

        String nomePapel;

        // Identificar o papel do usuario

        if ("Aluno".equalsIgnoreCase(tipoUsuario)) {

            nomePapel = "ROLE_ALUNO";

        } else if ("Servidor (Docente)".equalsIgnoreCase(tipoUsuario)) {

            nomePapel = "ROLE_PROFESSOR";

        } else {

            throw new OAuth2AuthenticationException(
                    new OAuth2Error("tipo_usuario_invalido"),
                    "Tipo de usuario nao permitido."
            );
        }

        if (matricula == null || matricula.isBlank()) {

            throw new OAuth2AuthenticationException(
                    new OAuth2Error("matricula_invalida"),
                    "Matricula nao fornecida pelo SUAP."
            );
        }

        // Buscar usuario no banco

        Usuario usuario = usuarioRepository
                .findByMatricula(matricula);

        // Criar usuario caso ainda nao exista

        if (usuario == null) {

            usuario = new Usuario();

            usuario.setMatricula(matricula);

        } else {

            // Impedir que o SUAP sobrescreva um administrador

            boolean isAdmin = usuario.getPapeis() != null
                    && usuario.getPapeis().stream()
                    .anyMatch(papel ->
                            "ROLE_ADMIN".equals(papel.getNome())
                    );

            if (isAdmin) {

                throw new OAuth2AuthenticationException(
                        new OAuth2Error("conta_administrativa"),
                        "Esta matricula pertence a uma conta administrativa."
                );
            }
        }

        // Buscar papel no banco

        Papel papel = papelRepository.findByNome(nomePapel);

        if (papel == null) {

            throw new OAuth2AuthenticationException(
                    new OAuth2Error("papel_nao_encontrado"),
                    "Papel nao cadastrado no banco de dados."
            );
        }

        // Atualizar os dados

        usuario.setNome(nome);
        usuario.setEmail(email);
        usuario.setSenha(null);
        usuario.setPapeis(new ArrayList<>(List.of(papel)));

        return usuarioRepository.save(usuario);
    }
}