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

public interface BeneficiarioRepository extends JpaRepository<Beneficiario, Integer> {

    List<Beneficiario> findByPropietarioIdAndEstadoOrderByIdAsc(Integer idUsuario, String estado);

    long countByPropietarioIdAndEstado(Integer idUsuario, String estado);

    boolean existsByPropietarioIdAndDniAndEstado(Integer idUsuario, String dni, String estado);

    Optional<Beneficiario> findByIdAndPropietarioIdAndEstado(Integer id, Integer idUsuario, String estado);

    List<Beneficiario> findByCorreoIgnoreCaseAndEstado(String correo, String estado);

    boolean existsByCorreoIgnoreCaseAndEstado(String correo, String estado);
}
