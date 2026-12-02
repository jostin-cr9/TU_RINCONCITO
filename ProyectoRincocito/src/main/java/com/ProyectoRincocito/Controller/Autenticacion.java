package com.ProyectoRincocito.Controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import javax.naming.AuthenticationException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.ProyectoRincocito.Security.JWTService;
@Controller
public class Autenticacion {
    
    private static final String COOKIE_NAME = "AUTH_TOKEN";

    private AuthenticationManager authenticationManager = null;
    private JWTService jwtService;
    private long expirationMs;

    public void AutenticacionController(
            AuthenticationManager authenticationManager,
            JWTService jwtService,
            @Value("${app.jwt.expiration-ms}") long expirationMs) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.expirationMs = expirationMs;
    }

    @PostMapping("/login")
    public String login(
            @RequestParam("usuario") String usuario,
            @RequestParam("clave") String clave,
            @RequestParam(required = false) String origen,
            HttpServletRequest request,
            HttpServletResponse response) {
        Authentication authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(usuario.trim(), clave)
        );
        String token = jwtService.generateToken(
            (org.springframework.security.core.userdetails.UserDetails)
                authentication.getPrincipal()
        );
        response.addHeader(
            HttpHeaders.SET_COOKIE,
            crearCookie(token, request, expirationMs).toString()
        );

        if (authentication.getAuthorities()
                .contains(new SimpleGrantedAuthority("ROLE_ADMIN"))) {
            return "redirect:/dashboard";
        }
        if (authentication.getAuthorities()
                .contains(new SimpleGrantedAuthority("ROLE_VENDEDOR"))) {
            return "redirect:/vendedor/pedidos";
        }
        return "redirect:/";
    }

    @PostMapping("/logout")
    public String logout(
            HttpServletRequest request,
            HttpServletResponse response) {
        response.addHeader(
            HttpHeaders.SET_COOKIE,
            crearCookie("", request, 0).toString()
        );
        return "redirect:/?logout=true";
    }

    private ResponseCookie crearCookie(
            String valor,
            HttpServletRequest request,
            long maxAgeMs) {
        return ResponseCookie.from(COOKIE_NAME, valor)
            .httpOnly(true)
            .secure(request.isSecure())
            .path("/")
            .maxAge(Math.max(0, maxAgeMs / 1000))
            .sameSite("Lax")
            .build();
    }
}
