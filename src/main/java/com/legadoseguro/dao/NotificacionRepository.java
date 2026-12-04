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

public interface NotificacionRepository extends JpaRepository<Notificacion, Integer> {

    List<Notificacion> findByUsuarioDestinatarioIdOrderByFechaEnvioDesc(Integer idUsuario, Pageable pagina);

    List<Notificacion> findByBeneficiarioDestinatarioIdInOrderByFechaEnvioDesc(Collection<Integer> ids, Pageable pagina);

    @Query("select max(n.fechaEnvio) from Notificacion n where n.beneficiarioDestinatario.id = :id and n.asunto = :asunto")
    Optional<LocalDateTime> ultimaConAsunto(@Param("id") Integer idBeneficiario, @Param("asunto") String asunto);

    long countByUsuarioDestinatarioIdAndEstado(Integer idUsuario, String estado);
}
