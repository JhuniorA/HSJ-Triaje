package com.hospital.sanjose.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;

import com.hospital.sanjose.client.TriajeAiClient;
import com.hospital.sanjose.dto.GuardarTriajeRequest;
import com.hospital.sanjose.dto.TriajeAiRequest;
import com.hospital.sanjose.dto.TriajeAiResponse;
import com.hospital.sanjose.dto.TriajeGuardadoResponse;
import com.hospital.sanjose.dto.TriajeHistorialResponse;
import com.hospital.sanjose.model.Especialidad;
import com.hospital.sanjose.model.Paciente;
import com.hospital.sanjose.model.TriajeChatbot;
import com.hospital.sanjose.repository.EspecialidadRepository;
import com.hospital.sanjose.repository.PacienteRepository;
import com.hospital.sanjose.repository.TriajeChatbotRepository;

@Service
@Validated
public class TriajeAiService {
    private static final Logger LOGGER = LoggerFactory.getLogger(TriajeAiService.class);
    private static final Pattern NORMALIZAR_TILDES = Pattern.compile("\\p{M}+");
    private static final Pattern NEGACION_ANTERIOR =
            Pattern.compile("\\b(?:no|sin|niega|niego)\\b(?:\\s+\\w+){0,2}\\s*$");
    private static final Pattern[] BANDERAS_ROJAS = {
        Pattern.compile("\\b(?:no puedo respirar|me ahogo|me falta el aire)\\b"),
        Pattern.compile("\\b(?:dolor|opresion|presion|aprieta)\\b.{0,40}\\b(?:pecho|torax)\\b"),
        Pattern.compile("\\b(?:convulsion|convulsiones|inconsciente|perdi el conocimiento|desmayo)\\b"),
        Pattern.compile("\\b(?:sangrado|hemorragia)\\b.{0,30}\\b(?:abundante|mucho|mucha|no para|incontrolable)\\b"),
        Pattern.compile("\\b(?:vomito|vomitando)\\b.{0,20}\\b(?:sangre|negro)\\b"),
        Pattern.compile("\\b(?:no quiero vivir|quitarme la vida|hacerme dano|suicid\\w*)\\b")
    };
    private static final Pattern SINTOMA_GRAVE =
            Pattern.compile("\\b(?:dolor|fiebre)\\b.{0,25}\\b(?:intenso|fuerte|severo|insoportable|39|40)\\b");
    private static final List<String> SINTOMAS_COMUNES = List.of(
            "dolor", "fiebre", "tos", "asma", "bronquitis", "diarrea", "vomito",
            "nauseas", "mareo", "sangrado", "fractura", "golpe", "ardor",
            "ansiedad", "vision borrosa", "embarazo", "orinar");

    private final TriajeAiClient client;
    private final PacienteRepository pacientes;
    private final EspecialidadRepository especialidades;
    private final TriajeChatbotRepository triajes;

    public TriajeAiService(
            TriajeAiClient client,
            PacienteRepository pacientes,
            EspecialidadRepository especialidades,
            TriajeChatbotRepository triajes) {
        this.client = client;
        this.pacientes = pacientes;
        this.especialidades = especialidades;
        this.triajes = triajes;
    }

    @PreAuthorize("hasRole('PACIENTE')")
    public TriajeAiResponse analizar(@Valid TriajeAiRequest request) {
        try {
            return client.analizar(request);
        } catch (RestClientException | IllegalStateException exception) {
            LOGGER.warn("No se pudo usar el servicio externo de triaje; se aplicara orientacion local: {}",
                    exception.getMessage());
            return analizarConRespaldo(request);
        }
    }

    private static TriajeAiResponse analizarConRespaldo(TriajeAiRequest request) {
        String texto = normalizar((request.historial() == null ? "" : request.historial())
                + " " + request.mensaje());
        boolean critico = contieneAlguno(texto, BANDERAS_ROJAS);
        boolean grave = !critico && contiene(texto, SINTOMA_GRAVE);
        List<String> sintomas = sintomasDetectados(texto);
        String prioridad = critico ? "CRITICA" : grave ? "ALTA" : "MEDIA";
        Recomendacion recomendacion = recomendarEspecialidad(texto);

        String respuesta = "Gracias por compartirlo. Aquí tienes una orientación inicial.";
        boolean sintomasActuales = !sintomasDetectados(normalizar(request.mensaje())).isEmpty();
        String orientacion = orientacion(prioridad, !sintomasActuales);

        return new TriajeAiResponse(
                "success",
                respuesta,
                orientacion,
                prioridad,
                recomendacion.nombre(),
                recomendacion.id(),
                0.0,
                sintomas,
                critico ? List.of("Se detectó una posible señal de alarma; requiere evaluación urgente.")
                        : List.of());
    }

    private static String orientacion(String prioridad, boolean necesitaMasDetalle) {
        String paso = switch (prioridad) {
            case "BAJA" -> "Puedes coordinar una consulta regular. Si el malestar empeora o persiste, "
                    + "busca atención médica.";
            case "ALTA" -> "Busca una evaluación médica hoy. Si el malestar se intensifica, acude a urgencias.";
            case "CRITICA" -> "Busca atención de urgencia ahora o llama a los servicios de emergencia locales. "
                    + "No esperes a continuar por este chat.";
            default -> "Te recomendamos coordinar una consulta médica pronto. Si empeoras o aparecen síntomas "
                    + "nuevos, busca atención antes.";
        };
        String aclaracion = necesitaMasDetalle ? " Aún necesito un poco más de detalle para orientarte: "
                + "describe dónde te molesta y desde cuándo (por ejemplo, dolor de cabeza, fiebre o dolor en un dedo)."
                : "";
        return "CRITICA".equals(prioridad) || "ALTA".equals(prioridad)
                ? paso + aclaracion
                : necesitaMasDetalle ? aclaracion.trim() + " " + paso : paso;
    }

    private static Recomendacion recomendarEspecialidad(String texto) {
        if (contienePalabras(texto, "nino", "nina", "bebe", "hijo", "infantil")) {
            return new Recomendacion(1, "Pediatría");
        }
        if (contienePalabras(texto, "pecho", "torax", "palpitaciones", "corazon", "taquicardia")) {
            return new Recomendacion(13, "Cardiología");
        }
        if (contienePalabras(texto, "tos", "asma", "bronquitis", "pulmon", "falta de aire",
                "falta el aire", "dificultad para respirar", "dificultad respiratoria",
                "no puedo respirar", "me ahogo", "respirar")) {
            return new Recomendacion(2, "Neumología");
        }
        if (contienePalabras(texto, "diarrea", "vomito", "dolor abdominal", "gastritis", "estomago", "nauseas")) {
            return new Recomendacion(6, "Gastroenterología");
        }
        if (contienePalabras(texto, "fractura", "golpe", "esguince", "rodilla", "tobillo", "caida")) {
            return new Recomendacion(10, "Traumatología");
        }
        if (contienePalabras(texto, "garganta", "oido", "nariz", "sinusitis", "ronquera", "otitis")) {
            return new Recomendacion(4, "Otorrinolaringología");
        }
        if (contienePalabras(texto, "ansiedad", "depresion", "estres", "panico", "insomnio",
                "suicida", "suicidio")) {
            return new Recomendacion(14, "Psiquiatría");
        }
        if (contienePalabras(texto, "ojo", "ojos", "vision", "vista borrosa", "lagrimeo")) {
            return new Recomendacion(17, "Oftalmología");
        }
        if (contienePalabras(texto, "convulsion", "desmayo", "mareo", "hormigueo", "migrena")) {
            return new Recomendacion(18, "Neurología");
        }
        if (contienePalabras(texto, "orinar", "prostata", "ardor al orinar", "renal")) {
            return new Recomendacion(20, "Urología");
        }
        if (contienePalabras(texto, "embarazo", "menstruacion", "ovarios", "flujo vaginal")) {
            return new Recomendacion(21, "Ginecología");
        }
        if (contienePalabras(texto, "fiebre", "virus", "infeccion", "covid", "gripe", "resfrio")) {
            return new Recomendacion(5, "Infectología");
        }
        return new Recomendacion(8, "Medicina General");
    }

    private static List<String> sintomasDetectados(String texto) {
        List<String> detectados = new ArrayList<>();
        for (String sintoma : SINTOMAS_COMUNES) {
            if (contienePalabras(texto, sintoma)) {
                detectados.add(sintoma);
            }
        }
        return List.copyOf(detectados);
    }

    private static boolean contienePalabras(String texto, String... palabras) {
        for (String palabra : palabras) {
            Pattern termino = Pattern.compile("\\b" + Pattern.quote(palabra) + "\\b");
            if (contiene(texto, termino)) {
                return true;
            }
        }
        return false;
    }

    private static boolean contieneAlguno(String texto, Pattern[] patrones) {
        for (Pattern patron : patrones) {
            if (contiene(texto, patron)) {
                return true;
            }
        }
        return false;
    }

    private static boolean contiene(String texto, Pattern patron) {
        Matcher matcher = patron.matcher(texto);
        while (matcher.find()) {
            String prefijo = texto.substring(Math.max(0, matcher.start() - 30), matcher.start());
            if (!NEGACION_ANTERIOR.matcher(prefijo).find()) {
                return true;
            }
        }
        return false;
    }

    private static String normalizar(String texto) {
        String descompuesto = Normalizer.normalize(texto.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return NORMALIZAR_TILDES.matcher(descompuesto).replaceAll("").replaceAll("[^a-z0-9]+", " ").trim();
    }

    private record Recomendacion(int id, String nombre) {}

    @Transactional
    @PreAuthorize("hasRole('PACIENTE')")
    public TriajeGuardadoResponse guardar(
            Integer usuarioId, @Valid GuardarTriajeRequest request) {
        Paciente paciente = pacientes.findByUsuario_Id(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontro el registro de paciente."));
        String derivacion = request.derivacion().trim();
        Especialidad especialidad = especialidades.findByNombreIgnoreCase(derivacion)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "La especialidad recomendada no existe en el catalogo."));

        TriajeChatbot triaje = new TriajeChatbot(
                paciente,
                request.transcripcion().trim(),
                limpiar(request.sintomasClave()),
                request.prioridad().trim().toUpperCase(Locale.ROOT),
                especialidad);
        TriajeChatbot guardado = triajes.save(triaje);
        return new TriajeGuardadoResponse(guardado.getId(), "Triaje guardado correctamente.");
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('PACIENTE')")
    public Page<TriajeHistorialResponse> historial(
            Integer usuarioId, int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "La pagina debe ser valida y el tamano maximo es 50.");
        }

        Paciente paciente = pacientes.findByUsuario_Id(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontro el registro de paciente."));
        return triajes.findByPaciente_IdOrderByFechaInteraccionDesc(
                        paciente.getId(), PageRequest.of(page, size))
                .map(TriajeAiService::toResponse);
    }

    private static TriajeHistorialResponse toResponse(TriajeChatbot triaje) {
        Especialidad especialidad = triaje.getRecomendacionEspecialidad();
        return new TriajeHistorialResponse(
                triaje.getId(),
                triaje.getTranscripcion(),
                triaje.getSintomasClave(),
                triaje.getPrioridad(),
                especialidad == null ? null : especialidad.getNombre(),
                triaje.getFechaInteraccion());
    }

    private static String limpiar(String value) {
        return value == null ? null : value.trim();
    }
}
