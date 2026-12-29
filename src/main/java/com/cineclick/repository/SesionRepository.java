package com.cineclick.repository;

import com.cineclick.model.Sesion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Optional;

public interface SesionRepository extends JpaRepository<Sesion, Long> {

    @Query("""
        select s.usuario.id from Sesion s
        where s.tokenHash = :tokenHash and s.expiraEn > :ahora and s.usuario.activo = true
        """)
    Optional<Long> buscarUsuarioVigente(String tokenHash, LocalDateTime ahora);

    @Modifying
    @Query("delete from Sesion s where s.tokenHash = :tokenHash")
    void borrarPorToken(String tokenHash);

    @Modifying
    @Query("delete from Sesion s where s.usuario.id = :usuarioId")
    void borrarPorUsuario(Long usuarioId);

    @Modifying
    @Query("delete from Sesion s where s.usuario.id = :usuarioId and s.tokenHash <> :tokenHash")
    void borrarOtras(Long usuarioId, String tokenHash);

    @Modifying
    @Query("delete from Sesion s where s.expiraEn <= :ahora")
    void borrarVencidas(LocalDateTime ahora);
}
