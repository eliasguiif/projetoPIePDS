package com.example.controllers;

import java.util.List;
import java.util.Comparator;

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


    // Exibir usuarios que acessaram pelo SUAP

    @GetMapping
    public String listarUsuarios(Model model) {


        // Buscar alunos e professores cadastrados

        List<String> nomes = usuarioRepository.findAll()
                .stream()

                // Considerar apenas usuarios com matricula

                .filter(usuario ->
                        usuario.getMatricula() != null
                        && !usuario.getMatricula().isBlank())


                // Considerar apenas alunos e professores

                .filter(usuario ->
                        usuario.getPapeis() != null
                        && usuario.getPapeis().stream()
                        .anyMatch(papel ->
                                "ROLE_ALUNO".equals(papel.getNome())
                                ||
                                "ROLE_PROFESSOR".equals(papel.getNome())))


                // Obter somente os nomes

                .map(Usuario::getNome)


                // Ignorar nomes invalidos

                .filter(nome ->
                        nome != null && !nome.isBlank())


                // Organizar em ordem alfabetica

                .sorted(Comparator.comparing(
                        String::toLowerCase))

                .toList();


        // Enviar somente os nomes para o HTML

        model.addAttribute("nomes", nomes);


        return "usuarios/lista";

    }

}
