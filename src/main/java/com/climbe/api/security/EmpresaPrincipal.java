package com.climbe.api.security;

import com.climbe.api.model.Empresa;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class EmpresaPrincipal implements UserDetails {

    private final Empresa empresa;

    public EmpresaPrincipal(Empresa empresa) {
        this.empresa = empresa;
    }

    public Integer getId() { return empresa.getId(); }
    public String getRazaoSocial() { return empresa.getRazaoSocial(); }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_EMPRESA"));
    }

    @Override public String getPassword() { return empresa.getSenhaHash(); }
    @Override public String getUsername() { return empresa.getEmail(); }
    @Override public boolean isEnabled() { return true; }
}
