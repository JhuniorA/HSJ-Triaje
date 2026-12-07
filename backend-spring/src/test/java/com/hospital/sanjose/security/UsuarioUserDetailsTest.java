package com.hospital.sanjose.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

class UsuarioUserDetailsTest {
    @Test
    void grantsOnlyTheAuthorityMatchingTheUserRole() {
        UsuarioUserDetails usuario = new UsuarioUserDetails(
                7, "Ana", "ana@example.com", "hash", "MEDICO", true);

        assertEquals(
                "ROLE_MEDICO",
                usuario.getAuthorities().iterator().next().getAuthority());
    }

    @Test
    void disablesUsersWhoseDatabaseStateIsNotActive() {
        UsuarioUserDetails usuario = new UsuarioUserDetails(
                8, "Luis", "luis@example.com", "hash", "PACIENTE", false);

        assertFalse(usuario.isEnabled());
    }
}
