package com.hospital.sanjose.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.hospital.sanjose.model.LogSistema;

public interface LogSistemaRepository extends JpaRepository<LogSistema, Integer>,
        JpaSpecificationExecutor<LogSistema> {
    @Query("""
            select count(l) from LogSistema l
            where l.fecha >= :inicio and l.fecha < :fin
            """)
    long contarEnRango(
            @Param("inicio") LocalDateTime inicio,
            @Param("fin") LocalDateTime fin);

    @Query("""
            select l.accion as accion, count(l) as total
            from LogSistema l
            group by l.accion
            order by count(l) desc
            """)
    List<AccionCount> contarAcciones();

    interface AccionCount {
        String getAccion();
        long getTotal();
    }
}
