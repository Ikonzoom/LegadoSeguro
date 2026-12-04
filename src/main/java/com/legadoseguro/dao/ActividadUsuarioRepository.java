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

public interface ActividadUsuarioRepository extends JpaRepository<ActividadUsuario, Integer> {

    boolean existsByUsuarioIdAndFechaAfter(Integer idUsuario, LocalDateTime fecha);

    @Query("select max(a.fecha) from ActividadUsuario a where a.usuario.id = :id")
    Optional<LocalDateTime> ultimaActividad(@Param("id") Integer idUsuario);

    List<ActividadUsuario> findByUsuarioIdAndTipoEventoAndFechaAfterOrderByFechaAsc(Integer idUsuario, String tipo, LocalDateTime desde);

    List<ActividadUsuario> findTop10ByUsuarioIdOrderByFechaDesc(Integer idUsuario);
}
