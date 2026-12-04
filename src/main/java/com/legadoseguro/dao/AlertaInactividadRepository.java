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

public interface AlertaInactividadRepository extends JpaRepository<AlertaInactividad, Integer> {

    List<AlertaInactividad> findByEstado(String estado);

    Optional<AlertaInactividad> findFirstByUsuarioIdAndEstadoOrderByIdDesc(Integer idUsuario, String estado);

    Optional<AlertaInactividad> findByTokenHash(String tokenHash);

    List<AlertaInactividad> findAllByOrderByIdDesc();
}
