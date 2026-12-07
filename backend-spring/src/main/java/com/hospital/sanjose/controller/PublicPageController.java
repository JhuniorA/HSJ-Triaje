package com.hospital.sanjose.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.hospital.sanjose.model.Especialidad;
import com.hospital.sanjose.repository.EspecialidadRepository;

@Controller
public class PublicPageController {
    private final EspecialidadRepository especialidades;

    public PublicPageController(EspecialidadRepository especialidades) {
        this.especialidades = especialidades;
    }

    @GetMapping("/nosotros")
    public String nosotros(Model model) {
        model.addAttribute("titulo", "Nosotros");
        model.addAttribute("descripcion",
                "El Hospital San José de Chincha brinda servicios médicos integrales "
                + "a la población de Chincha y zonas aledañas.");
        model.addAttribute("parrafos", List.of(
                "Somos un establecimiento público de salud de categoría II-1, "
                        + "perteneciente a DIRESA Ica.",
                "Nuestra misión es ofrecer atención oportuna, segura y humanizada, "
                        + "combinando el servicio presencial con herramientas digitales."));
        return "public/nosotros";
    }

    @GetMapping("/servicios")
    public String servicios(Model model) {
        model.addAttribute("titulo", "Nuestros servicios");
        model.addAttribute("descripcion",
                "Atención asistencial y herramientas digitales para acompañar a nuestros pacientes.");
        model.addAttribute("parrafos", List.of(
                "Consulta externa por especialidad, emergencias las 24 horas, "
                        + "hospitalización, laboratorio clínico, diagnóstico por imágenes y farmacia.",
                "La plataforma permite consultar citas, acceder al historial y utilizar "
                        + "el triaje digital como orientación inicial."));
        return "public/servicios";
    }

    @GetMapping("/contacto")
    public String contacto(Model model) {
        model.addAttribute("titulo", "Contáctanos");
        model.addAttribute("descripcion",
                "Estamos para orientarte. Para emergencias médicas, acude directamente "
                + "al establecimiento o comunícate con los servicios de emergencia.");
        model.addAttribute("parrafos", List.of(
                "Dirección: Av. Abelardo Alva Maurtua N.° 600, Chincha Alta, Ica.",
                "Teléfono: (056) 261-232.",
                "Correo: informes@hsjch.gob.pe."));
        return "public/contacto";
    }

    @GetMapping("/especialidades")
    public String especialidades(Model model) {
        List<Especialidad> disponibles = especialidades.findAll().stream()
                .sorted((left, right) -> left.getNombre().compareToIgnoreCase(right.getNombre()))
                .toList();
        model.addAttribute("especialidades", disponibles);
        return "public/especialidades";
    }

    @GetMapping("/recuperar")
    public String recuperar(
            @RequestParam(required = false) String correo,
            Model model) {
        model.addAttribute("correo_prefill", correo == null ? "" : correo);
        return "public/recuperar";
    }

    @GetMapping({"/nueva-password", "/nueva_password"})
    public String nuevaPassword() {
        return "public/nueva_password";
    }

    @GetMapping("/verificar_codigo")
    public String verificarCodigo(
            @RequestParam(required = false) String correo,
            Model model) {
        model.addAttribute("correo_prefill", correo == null ? "" : correo);
        return "public/verificar_codigo";
    }
}
