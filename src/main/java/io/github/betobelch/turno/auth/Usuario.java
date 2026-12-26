package io.github.betobelch.turno.auth;

import io.github.betobelch.turno.comum.Entidade;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import java.util.HashSet;
import java.util.Set;

@Entity
public class Usuario extends Entidade {

    private String nome;
    private String email;
    private String senhaHash;

    @Enumerated(EnumType.STRING)
    private Perfil perfil;

    private String funcionarioId;

    /** Setores do gestor. O setor do funcionário vem do cadastro dele. */
    @ElementCollection
    @CollectionTable(name = "usuario_setor", joinColumns = @JoinColumn(name = "usuario_id"))
    @Column(name = "setor_id")
    private Set<String> setores = new HashSet<>();

    protected Usuario() {}

    private Usuario(String id, String nome, String email, String senhaHash, Perfil perfil) {
        super(id);
        this.nome = nome;
        this.email = email;
        this.senhaHash = senhaHash;
        this.perfil = perfil;
    }

    public static Usuario admin(String id, String nome, String email, String senhaHash) {
        return new Usuario(id, nome, email, senhaHash, Perfil.ADMIN);
    }

    public static Usuario gestor(String id, String nome, String email, String senhaHash, Set<String> setores) {
        Usuario usuario = new Usuario(id, nome, email, senhaHash, Perfil.GESTOR);
        usuario.setores.addAll(setores);
        return usuario;
    }

    public static Usuario funcionario(String funcionarioId, String nome, String email, String senhaHash) {
        Usuario usuario = new Usuario(funcionarioId, nome, email, senhaHash, Perfil.FUNCIONARIO);
        usuario.funcionarioId = funcionarioId;
        return usuario;
    }

    public String getNome() {
        return nome;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public Perfil getPerfil() {
        return perfil;
    }

    public String getFuncionarioId() {
        return funcionarioId;
    }

    public Set<String> getSetores() {
        return setores;
    }
}
