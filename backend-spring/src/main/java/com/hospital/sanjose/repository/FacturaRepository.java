package com.hospital.sanjose.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.hospital.sanjose.model.Factura;

public interface FacturaRepository extends JpaRepository<Factura, Integer> {
    boolean existsByCita_Id(Integer citaId);

    @EntityGraph(attributePaths = {
            "cita", "cita.paciente", "cita.paciente.usuario",
            "cita.medico", "cita.medico.usuario"
    })
    List<Factura> findAllByOrderByIdDesc();

    @Query("""
            select e.nombre, coalesce(sum(f.montoTotal), 0)
            from Factura f join f.cita c join c.medico m join m.especialidad e
            group by e.nombre order by sum(f.montoTotal) desc
            """)
    List<Object[]> ingresosPorEspecialidad();
}
