package com.example.tactech_backend.repository;

import com.example.tactech_backend.entity.Inspeccion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InspeccionRepository extends JpaRepository<Inspeccion, String> {

    List<Inspeccion> findAllByOrderByFechaActualizacionDesc();

    List<Inspeccion> findByInspectorCorreoIgnoreCaseOrderByFechaActualizacionDesc(String inspectorCorreo);

    List<Inspeccion> findByTicket_IdOrderByFechaActualizacionDesc(String ticketId);

    boolean existsByInspector_Id(Long inspectorId);

    long countByTicket_Id(String ticketId);

    /** Una sola inspeccion por ticket: ¿ya tiene otra (asignada o realizada)? */
    boolean existsByTicket_IdAndIdNot(String ticketId, String id);
}
