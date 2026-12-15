package com.example;

import java.util.Scanner;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class GeradorSenha {

    public static void main(String[] args) {

        // Ler a senha administrativa
        try (Scanner scanner = new Scanner(System.in)) {

            System.out.print("Digite a senha administrativa: ");
            String senha = scanner.nextLine();

            // Gerar o hash BCrypt da senha
            BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
            String hash = encoder.encode(senha);

            System.out.println("Hash da senha:");
            System.out.println(hash);
        }
    }
}