package com.example.config;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;

import com.example.models.Usuario;
import com.example.services.SuapUsuarioService;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class WebSecurityConfig {

    private final SuapUsuarioService suapUsuarioService;

    public WebSecurityConfig(SuapUsuarioService suapUsuarioService) {
        this.suapUsuarioService = suapUsuarioService;
    }

    // Configurar autenticação e controle de acesso
    @Bean
    public SecurityFilterChain filterChain(
            HttpSecurity http,
            ClientRegistrationRepository clientRegistrationRepository)
            throws Exception {

        http
            // Permissões de acesso às páginas
            .authorizeHttpRequests(authorize -> authorize
                .requestMatchers(
                    "/",
                    "/login",
                    "/login-admin",
                    "/oauth2/**",
                    "/login/oauth2/**",
                    "/favicon.ico",
                    "/error"
                ).permitAll()
                .requestMatchers(
                    "/usuarios/**",
                    "/administrativo/**"
                ).hasRole("ADMIN")
                .anyRequest().authenticated()
            )

            // Redirecionar usuários não autenticados
            .exceptionHandling(exception -> exception
                .authenticationEntryPoint(
                    new LoginUrlAuthenticationEntryPoint("/login")
                )
            )

            // Configurar login administrativo
            .formLogin(formLogin -> formLogin
                .loginPage("/login-admin")
                .loginProcessingUrl("/login-admin")
                .defaultSuccessUrl("/", true)
                .failureUrl("/login-admin?error")
                .permitAll()
            )

            // Configurar autenticação pelo SUAP
            .oauth2Login(oauth2 -> oauth2
                .loginPage("/login")
                .defaultSuccessUrl("/", true)
                .authorizationEndpoint(endpoint -> endpoint
                    .authorizationRequestResolver(
                        authorizationRequestResolver(
                            clientRegistrationRepository
                        )
                    )
                )
                .userInfoEndpoint(userInfo -> userInfo
                    .userService(suapUserService())
                )
                .failureUrl("/login?error")
            )

            // Configurar encerramento da sessão
            .logout(logout -> logout.permitAll());

        return http.build();
    }

    // Processar usuários autenticados pelo SUAP
    @Bean
    public OAuth2UserService<OAuth2UserRequest, OAuth2User> suapUserService() {

        DefaultOAuth2UserService service =
                new DefaultOAuth2UserService();

        return userRequest -> {

            OAuth2User usuarioSuap = service.loadUser(userRequest);

            // Cadastrar ou atualizar usuário no banco de dados
            Usuario usuario = suapUsuarioService.salvarUsuario(usuarioSuap);

            // Definir permissões do usuário
            Set<GrantedAuthority> permissoes = new HashSet<>();

            usuario.getPapeis().forEach(papel ->
                permissoes.add(
                    new SimpleGrantedAuthority(papel.getNome())
                )
            );

            // Manter somente os atributos necessários
            Map<String, Object> atributos = new HashMap<>();

            atributos.put("identificacao", usuario.getMatricula());
            atributos.put("nome", usuario.getNome());
            atributos.put("email", usuario.getEmail());
            atributos.put("tipo_usuario",
                    usuarioSuap.getAttribute("tipo_usuario"));

            return new DefaultOAuth2User(
                    permissoes,
                    atributos,
                    "identificacao");
        };
    }

    // Solicitar autenticação no SUAP
    private OAuth2AuthorizationRequestResolver authorizationRequestResolver(
            ClientRegistrationRepository repository) {

        DefaultOAuth2AuthorizationRequestResolver resolver =
                new DefaultOAuth2AuthorizationRequestResolver(
                    repository,
                    "/oauth2/authorization");

        resolver.setAuthorizationRequestCustomizer(builder ->
            builder.additionalParameters(params ->
                params.put("prompt", "login")
            )
        );

        return resolver;
    }

    // Utilizar BCrypt para proteger senhas locais
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}