package com.example.controllers;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.example.models.Usuario;
import com.example.repositories.UsuarioRepository;

@Controller
@RequestMapping("/usuarios")
@PreAuthorize("hasRole('ADMIN')")
public class UsuarioController {

    @Autowired
    private UsuarioRepository usuarioRepository;

    // Listar usuários que acessaram pelo SUAP
    @GetMapping
    public String listarUsuarios(Model model) {

        List<String> nomes = usuarioRepository.findAll()
                .stream()
                .filter(this::usuarioSuap)
                .map(Usuario::getNome)
                .filter(nome -> nome != null && !nome.isBlank())
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();

        model.addAttribute("nomes", nomes);

        return "usuarios/lista";
    }

    // Identificar alunos e professores
    private boolean usuarioSuap(Usuario usuario) {

        return usuario.getMatricula() != null
                && !usuario.getMatricula().isBlank()
                && usuario.getPapeis() != null
                && usuario.getPapeis().stream().anyMatch(papel ->
                        "ROLE_ALUNO".equals(papel.getNome())
                        || "ROLE_PROFESSOR".equals(papel.getNome()));
    }
}