package io.github.betobelch.turno.auditoria;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface RegistroAuditoriaRepository
        extends JpaRepository<RegistroAuditoria, UUID>, JpaSpecificationExecutor<RegistroAuditoria> {}
