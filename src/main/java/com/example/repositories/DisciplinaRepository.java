package com.example.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.models.Disciplina;

public interface DisciplinaRepository extends JpaRepository<Disciplina, Long> {

    // Listar todas as disciplinas em ordem alfabética
    List<Disciplina> findAllByOrderByNomeAsc();

    // Listar disciplinas ativas em ordem alfabética
    List<Disciplina> findByAtivoTrueOrderByNomeAsc();

    // Verificar existência de disciplina pelo nome
    boolean existsByNomeIgnoreCase(String nome);
}