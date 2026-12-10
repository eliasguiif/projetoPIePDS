package com.example.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.example.models.Usuario;
import com.example.repositories.UsuarioRepository;

@Service
public class UsuarioDetailServiceImpl implements UserDetailsService {

    @Autowired
    private UsuarioRepository ur;

    @Override
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {

        Usuario usuario = ur.findByMatricula(username);

        if (usuario == null) {
            throw new UsernameNotFoundException(
                    "Credenciais invalidas!"
            );
        }

        boolean isAdmin = usuario.getAuthorities() != null
                && usuario.getAuthorities().stream()
                .anyMatch(papel ->
                        "ROLE_ADMIN".equals(papel.getAuthority())
                );

        if (!isAdmin) {
            throw new UsernameNotFoundException(
                    "Credenciais invalidas!"
            );
        }

        return usuario;
    }
}