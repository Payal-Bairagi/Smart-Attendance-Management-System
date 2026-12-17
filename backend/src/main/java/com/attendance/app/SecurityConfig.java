package com.attendance.app;

import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@Configuration
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
    @Bean UserDetailsService users(AccountRepository accounts){
        return email -> {
            Account a=accounts.findByEmail(email.toLowerCase(java.util.Locale.ROOT))
                .orElseThrow(()->new UsernameNotFoundException("Invalid credentials"));
            return User.withUsername(a.email).password(a.passwordHash).roles(a.role.name()).disabled(!a.active).build();
        };
    }
    @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(a->a.requestMatchers("/","/index.html","/app.js","/style.css","/favicon.ico","/api/auth/config","/api/auth/csrf","/api/auth/login","/error").permitAll()
            .anyRequest().authenticated())
            .csrf(c->c.csrfTokenRepository(new HttpSessionCsrfTokenRepository())
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
            .formLogin(f->f.loginProcessingUrl("/api/auth/login").usernameParameter("email")
                .successHandler((req,res,auth)->res.setStatus(204))
                .failureHandler((req,res,ex)->res.sendError(401,"Invalid email or password")))
            .logout(l->l.logoutUrl("/api/auth/logout").logoutSuccessHandler((req,res,auth)->res.setStatus(204)))
            .exceptionHandling(e->e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)));
        return http.build();
    }
}
