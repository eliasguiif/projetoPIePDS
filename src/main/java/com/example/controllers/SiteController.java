package com.example.controllers;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SiteController {

    // Página inicial
    @GetMapping("/")
    public String index() {
        return "site/index";
    }

    // Página de login
    @GetMapping("/login")
    public String login() {
        return "login/login";
    }

    // Login administrativo
    @GetMapping("/login-admin")
    public String loginAdmin() {
        return "login/login-admin";
    }

    // Página de logout
    @GetMapping("/logout")
    public String logout() {
        return "login/logout";
    }
}