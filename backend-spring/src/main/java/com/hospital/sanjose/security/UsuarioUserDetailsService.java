package com.hospital.sanjose.security;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hospital.sanjose.model.Usuario;
import com.hospital.sanjose.repository.UsuarioRepository;

@Service
public class UsuarioUserDetailsService implements UserDetailsService, UserDetailsPasswordService {
    private final UsuarioRepository usuarios;

    public UsuarioUserDetailsService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String correo) {
        Usuario usuario = usuarios.findByCorreo(correo)
                .orElseThrow(() -> new UsernameNotFoundException("Credenciales invalidas."));
        return UsuarioUserDetails.desde(usuario);
    }

    @Override
    @Transactional
    public UserDetails updatePassword(UserDetails user, String newPassword) {
        Usuario usuario = usuarios.findByCorreo(user.getUsername())
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado."));
        usuario.actualizarClave(newPassword);
        return UsuarioUserDetails.desde(usuarios.save(usuario));
    }
}
