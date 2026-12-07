package com.hospital.sanjose.controller;

import java.util.Objects;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.validation.Valid;

import com.hospital.sanjose.dto.RegistroPacienteRequest;
import com.hospital.sanjose.service.RegistroPacienteService;

@Controller
public class RegistroPageController {
    private final RegistroPacienteService service;

    public RegistroPageController(RegistroPacienteService service) {
        this.service = service;
    }

    @GetMapping("/registro")
    public String registro(Model model) {
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new RegistroPacienteRequest(
                    "", "", "", "", "", "", "", null, "", "", "PARTICULAR", ""));
        }
        return "public/registro";
    }

    @PostMapping("/registro")
    public String registrar(
            @Valid @ModelAttribute("form") RegistroPacienteRequest form,
            BindingResult binding,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (!Objects.equals(form.clave(), form.confirmarClave())) {
            binding.rejectValue("confirmarClave", "mismatch", "Las contraseñas no coinciden.");
        }
        if (binding.hasErrors()) {
            return "public/registro";
        }

        try {
            if (!service.registrar(form)) {
                binding.rejectValue("correo", "duplicate", "El correo ya está registrado.");
                return "public/registro";
            }
        } catch (IllegalArgumentException exception) {
            model.addAttribute("error", exception.getMessage());
            return "public/registro";
        } catch (DataIntegrityViolationException exception) {
            model.addAttribute("error", "El correo o DNI ya están registrados.");
            return "public/registro";
        }

        redirectAttributes.addFlashAttribute(
                "registroExitoso", "Registro exitoso. Ahora puedes iniciar sesión.");
        return "redirect:/login";
    }
}
