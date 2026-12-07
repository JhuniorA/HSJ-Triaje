package com.hospital.sanjose.security;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.hospital.sanjose.model.EstadoUsuario;
import com.hospital.sanjose.model.Usuario;

public record UsuarioUserDetails(
        Integer id,
        String nombres,
        String correo,
        String clave,
        String rol,
        boolean activo) implements UserDetails {

    public static UsuarioUserDetails desde(Usuario usuario) {
        return new UsuarioUserDetails(
                usuario.getId(),
                usuario.getNombres(),
                usuario.getCorreo(),
                usuario.getClave(),
                usuario.getTipoUsuario().name(),
                usuario.getEstado() == EstadoUsuario.ACTIVO);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    @Override
    public String getPassword() {
        return clave;
    }

    @Override
    public String getUsername() {
        return correo;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return activo;
    }
}
