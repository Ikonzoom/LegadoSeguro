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

public interface MensajePostumoRepository extends JpaRepository<MensajePostumo, Integer> {

    List<MensajePostumo> findByUsuarioIdOrderByFechaRegistroDesc(Integer idUsuario);

    long countByUsuarioId(Integer idUsuario);

    @Query("select m from MensajePostumo m where m.usuario.id = :propietario and (m.beneficiario is null or m.beneficiario.id = :heredero) order by m.fechaRegistro")
    List<MensajePostumo> paraHeredero(@Param("propietario") Integer idPropietario, @Param("heredero") Integer idBeneficiario);
}
