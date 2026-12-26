package io.github.betobelch.turno.comum;

import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

/** Entidade com id escolhido pela aplicação. Sem isto, o Spring Data faria uma consulta antes de cada inserção. */
@MappedSuperclass
public abstract class Entidade implements Persistable<String> {

    @Id
    private String id;

    @Transient
    private boolean nova = true;

    protected Entidade() {}

    protected Entidade(String id) {
        this.id = id;
    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return nova;
    }

    @PostLoad
    @PostPersist
    void marcarComoGravada() {
        nova = false;
    }
}
