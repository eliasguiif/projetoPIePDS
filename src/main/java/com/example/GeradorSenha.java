package com.example;

import java.util.Scanner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class GeradorSenha {

    public static void main(String[] args) {

        Scanner scanner = new Scanner(System.in);

        System.out.print("Digite a senha administrativa: ");
        String senha = scanner.nextLine();

        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

        System.out.println("Hash da senha:");
        System.out.println(encoder.encode(senha));

        scanner.close();
    }
}