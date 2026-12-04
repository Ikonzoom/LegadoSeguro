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

public interface AuditoriaRepository extends JpaRepository<Auditoria, Integer> {

    List<Auditoria> findByUsuarioIdOrderByFechaDesc(Integer idUsuario, Pageable pagina);

    @Query("select a from Auditoria a left join a.usuario u where (:accion = '' or a.accion = :accion) and (:texto = '' or lower(coalesce(u.correo, '')) like :texto or lower(coalesce(a.descripcion, '')) like :texto) and a.fecha >= :desde and a.fecha < :hasta order by a.fecha desc")
    List<Auditoria> buscar(@Param("accion") String accion, @Param("texto") String texto, @Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta, Pageable pagina);

    @Query("select distinct a.accion from Auditoria a order by a.accion")
    List<String> acciones();
}
