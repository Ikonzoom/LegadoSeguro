package com.legadoseguro.dao;

import com.legadoseguro.model.*;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface ProcesoActivoRepository extends JpaRepository<ProcesoActivo, ProcesoActivo.Clave> {

    List<ProcesoActivo> findByProcesoId(Integer idProceso);

    @Query("select count(pa) > 0 from ProcesoActivo pa where pa.activo.id = :id and pa.proceso.fechaFin is null")
    boolean enProcesoAbierto(@Param("id") Integer idActivo);
}
