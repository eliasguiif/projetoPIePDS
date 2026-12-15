package com.example.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.models.Papel;
import com.example.models.Usuario;
import com.example.repositories.PapelRepository;
import com.example.repositories.UsuarioRepository;

@Service
public class SuapUsuarioService {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PapelRepository papelRepository;

    // Cadastrar ou atualizar usuário do SUAP
    @Transactional
    public Usuario salvarUsuario(OAuth2User usuarioSuap) {

        String matricula = usuarioSuap.getAttribute("identificacao");
        String nome = usuarioSuap.getAttribute("nome");
        String email = usuarioSuap.getAttribute("email");
        String tipoUsuario = usuarioSuap.getAttribute("tipo_usuario");

        String nomePapel = identificarPapel(tipoUsuario);

        if (matricula == null || matricula.isBlank()) {
            throw erroAutenticacao(
                    "matricula_invalida",
                    "Matrícula não fornecida pelo SUAP.");
        }

        Usuario usuario = usuarioRepository.findByMatricula(matricula);

        // Criar usuário ou proteger conta administrativa
        if (usuario == null) {
            usuario = new Usuario();
            usuario.setMatricula(matricula);
        } else if (isAdmin(usuario)) {
            throw erroAutenticacao(
                    "conta_administrativa",
                    "Esta matrícula pertence a uma conta administrativa.");
        }

        Papel papel = papelRepository.findByNome(nomePapel);

        if (papel == null) {
            throw erroAutenticacao(
                    "papel_nao_encontrado",
                    "Papel não cadastrado no banco de dados.");
        }

        // Atualizar dados do usuário
        usuario.setNome(nome);
        usuario.setEmail(email);
        usuario.setSenha(null);
        usuario.setPapeis(new ArrayList<>(List.of(papel)));

        return usuarioRepository.save(usuario);
    }

    // Identificar papel pelo tipo de usuário do SUAP
    private String identificarPapel(String tipoUsuario) {

        if ("Aluno".equalsIgnoreCase(tipoUsuario)) {
            return "ROLE_ALUNO";
        }

        if ("Servidor (Docente)".equalsIgnoreCase(tipoUsuario)) {
            return "ROLE_PROFESSOR";
        }

        throw erroAutenticacao(
                "tipo_usuario_invalido",
                "Tipo de usuário não permitido.");
    }

    // Verificar se o usuário é administrador
    private boolean isAdmin(Usuario usuario) {

        return usuario.getPapeis() != null
                && usuario.getPapeis().stream()
                        .anyMatch(papel ->
                                "ROLE_ADMIN".equals(papel.getNome()));
    }

    // Gerar erro de autenticação
    private OAuth2AuthenticationException erroAutenticacao(
            String codigo, String mensagem) {

        return new OAuth2AuthenticationException(
                new OAuth2Error(codigo), mensagem);
    }
}