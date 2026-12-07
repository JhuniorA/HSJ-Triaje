package com.hospital.sanjose.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class AutenticacionService {
    private final AuthenticationManager authenticationManager;

    public AutenticacionService(AuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    public Authentication autenticar(String correo, String clave) {
        return authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(correo.trim(), clave));
    }
}
