package com.hospital.sanjose.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hospital.sanjose.model.TipoUsuario;
import com.hospital.sanjose.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {
    Optional<Usuario> findByCorreo(String correo);

    boolean existsByCorreo(String correo);

    boolean existsByCorreoAndIdNot(String correo, Integer id);

    java.util.List<Usuario> findByTipoUsuarioOrderByNombresAsc(TipoUsuario tipoUsuario);
}
