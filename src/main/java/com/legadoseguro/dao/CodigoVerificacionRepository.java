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

public interface CodigoVerificacionRepository extends JpaRepository<CodigoVerificacion, Integer> {

    List<CodigoVerificacion> findByPropositoAndDestinoAndUsadoFalse(String proposito, String destino);

    Optional<CodigoVerificacion> findFirstByPropositoAndDestinoAndUsadoFalseAndFechaExpiracionAfterOrderByIdDesc(String proposito, String destino, LocalDateTime ahora);

    @Modifying
    @Query("update CodigoVerificacion c set c.usado = true where c.id = :id and c.usado = false")
    int marcarUsado(@Param("id") Integer id);

    /** Borra los códigos de un usuario (al reemplazar un registro que nunca se confirmó). */
    @Modifying
    @Query("delete from CodigoVerificacion c where c.usuario = :usuario")
    int borrarDeUsuario(@Param("usuario") com.legadoseguro.model.Usuario usuario);
}
