package com.climbe.api.security;

import com.climbe.api.model.Usuario;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class UsuarioPrincipal implements UserDetails {

    private final Usuario usuario;
    private final List<GrantedAuthority> authorities;

    public UsuarioPrincipal(Usuario usuario, List<GrantedAuthority> authorities) {
        this.usuario = usuario;
        this.authorities = authorities;
    }

    public Integer getId() { return usuario.getId(); }
    public String getNomeCompleto() { return usuario.getNomeCompleto(); }
    public String getCargo() { return usuario.getCargo() != null ? usuario.getCargo().getNomeCargo() : null; }

    @Override public Collection<? extends GrantedAuthority> getAuthorities() { return authorities; }
    @Override public String getPassword() { return usuario.getSenhaHash(); }
    @Override public String getUsername() { return usuario.getEmail(); }
    @Override public boolean isEnabled() { return !"INATIVO".equals(usuario.getSituacao()); }
}
