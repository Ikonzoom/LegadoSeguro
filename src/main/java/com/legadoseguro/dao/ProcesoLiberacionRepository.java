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

public interface ProcesoLiberacionRepository extends JpaRepository<ProcesoLiberacion, Integer> {

    List<ProcesoLiberacion> findByPropietarioIdOrderByIdDesc(Integer idUsuario);

    boolean existsByPropietarioIdAndFechaFinIsNull(Integer idUsuario);

    Optional<ProcesoLiberacion> findFirstByPropietarioIdAndFechaFinIsNullOrderByIdDesc(Integer idUsuario);

    List<ProcesoLiberacion> findByEstadoAndFechaFinIsNull(String estado);

    List<ProcesoLiberacion> findAllByOrderByIdDesc();

    long countByFechaFinIsNull();

    long countByEstado(String estado);

    Optional<ProcesoLiberacion> findFirstByReporteOrigenId(Integer idReporte);
}
