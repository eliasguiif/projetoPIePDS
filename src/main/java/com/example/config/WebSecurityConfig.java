package com.example.config;

import org.springframework.context.annotation.Bean;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;

import org.springframework.beans.factory.annotation.Autowired;

import com.example.services.SuapUsuarioService;
import com.example.models.Usuario;

import java.util.Map;
import java.util.HashMap;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;

import java.util.HashSet;
import java.util.Set;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;

import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class WebSecurityConfig {
	
	@Autowired
	private SuapUsuarioService suapUsuarioService;

    @Bean
    public SecurityFilterChain filterChain(
            HttpSecurity http,
            ClientRegistrationRepository clientRegistrationRepository
    ) throws Exception {

        http.authorizeHttpRequests(autorize -> autorize
        		.requestMatchers(
        		        "/",
        		        "/login",
        		        "/login-admin",
        		        "/oauth2/**",
        		        "/login/oauth2/**",
        		        "/favicon.ico",
        		        "/error"
        		).permitAll()
        		
                .requestMatchers("/usuarios/**", "/administrativo/**").hasRole("ADMIN")
                .anyRequest().authenticated()
        )
        .exceptionHandling(exception -> exception
        	    .authenticationEntryPoint(
        	        new LoginUrlAuthenticationEntryPoint("/login")
        	    )
        	)
        .formLogin(formLogin -> formLogin
                .loginPage("/login-admin")
                .loginProcessingUrl("/login-admin")
                .defaultSuccessUrl("/", true)
                .failureUrl("/login-admin?error")
                .permitAll()
        )
        
        .oauth2Login(oauth2 -> oauth2
                .loginPage("/login")
                .defaultSuccessUrl("/", true)
                .authorizationEndpoint(endpoint -> endpoint
                        .authorizationRequestResolver(
                                authorizationRequestResolver(clientRegistrationRepository)
                        )
                )
                .userInfoEndpoint(userInfo -> userInfo
                        .userService(suapUserService())
                )
                .failureHandler((request, response, exception) -> {
                    exception.printStackTrace();
                    response.sendRedirect("/login?error");
                })
        )
        
        
        .logout(logout -> logout.permitAll());

        return http.build();
    }
    @Bean
    public OAuth2UserService<OAuth2UserRequest, OAuth2User> suapUserService() {

        DefaultOAuth2UserService service =
                new DefaultOAuth2UserService();

        return userRequest -> {

            OAuth2User usuarioSuap = service.loadUser(userRequest);

            // Cadastrar ou atualizar usuario no MySQL

            Usuario usuario = suapUsuarioService
                    .salvarUsuario(usuarioSuap);

            // Definir permissoes

            Set<GrantedAuthority> permissoes = new HashSet<>();

            usuario.getPapeis().forEach(papel ->
                    permissoes.add(
                            new SimpleGrantedAuthority(papel.getNome())
                    )
            );

            // Manter somente os atributos necessarios

            Map<String, Object> atributos = new HashMap<>();

            atributos.put("identificacao", usuario.getMatricula());
            atributos.put("nome", usuario.getNome());
            atributos.put("email", usuario.getEmail());
            atributos.put("tipo_usuario",
                    usuarioSuap.getAttribute("tipo_usuario"));

            System.out.println("Tipo de usuario: "
                    + usuarioSuap.getAttribute("tipo_usuario"));

            System.out.println("Permissoes: " + permissoes);

            return new DefaultOAuth2User(
                    permissoes,
                    atributos,
                    "identificacao"
            );
        };
    }
    
    private OAuth2AuthorizationRequestResolver authorizationRequestResolver(
            ClientRegistrationRepository repository) {

        DefaultOAuth2AuthorizationRequestResolver resolver =
                new DefaultOAuth2AuthorizationRequestResolver(
                        repository,
                        "/oauth2/authorization"
                );

        resolver.setAuthorizationRequestCustomizer(builder ->
                builder.additionalParameters(params ->
                        params.put("prompt", "login")
                )
        );

        return resolver;
    }
    
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
