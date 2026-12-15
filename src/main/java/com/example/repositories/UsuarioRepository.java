package com.example.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.models.Usuario;

import jakarta.persistence.LockModeType;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    // Buscar usuário pela matrícula
    Usuario findByMatricula(String matricula);

    // Buscar usuário com bloqueio para operações simultâneas
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM Usuario u WHERE u.matricula = :matricula")
    Usuario buscarParaInscricao(@Param("matricula") String matricula);
}