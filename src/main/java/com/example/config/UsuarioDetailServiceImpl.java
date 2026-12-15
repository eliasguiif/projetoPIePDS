package com.example.config;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.example.models.Usuario;
import com.example.repositories.UsuarioRepository;

@Service
public class UsuarioDetailServiceImpl implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    public UsuarioDetailServiceImpl(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {

        // Buscar usuário pela matrícula
        Usuario usuario = usuarioRepository.findByMatricula(username);

        if (usuario == null) {
            throw new UsernameNotFoundException("Credenciais inválidas!");
        }

        // Restringir a autenticação local aos administradores
        boolean isAdmin = usuario.getAuthorities() != null
                && usuario.getAuthorities().stream()
                        .anyMatch(papel ->
                                "ROLE_ADMIN".equals(papel.getAuthority()));

        if (!isAdmin) {
            throw new UsernameNotFoundException("Credenciais inválidas!");
        }

        return usuario;
    }
}