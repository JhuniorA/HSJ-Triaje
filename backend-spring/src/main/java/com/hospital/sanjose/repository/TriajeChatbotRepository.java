package com.hospital.sanjose.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.hospital.sanjose.model.TriajeChatbot;

public interface TriajeChatbotRepository extends JpaRepository<TriajeChatbot, Integer> {
    Page<TriajeChatbot> findByPaciente_IdOrderByFechaInteraccionDesc(
            Integer pacienteId, Pageable pageable);

    @Query("select t.prioridad, count(t) from TriajeChatbot t group by t.prioridad order by count(t) desc")
    java.util.List<Object[]> contarPorPrioridad();

    long countByPrioridadIgnoreCaseIn(java.util.Collection<String> prioridades);
}
