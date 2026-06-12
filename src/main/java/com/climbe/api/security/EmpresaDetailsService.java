package com.climbe.api.security;

import com.climbe.api.model.Empresa;
import com.climbe.api.repository.EmpresaRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service("empresaDetailsService")
public class EmpresaDetailsService implements UserDetailsService {

    private final EmpresaRepository empresaRepository;

    public EmpresaDetailsService(EmpresaRepository empresaRepository) {
        this.empresaRepository = empresaRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Empresa empresa = empresaRepository.findByEmail(email)
            .orElseThrow(() -> new UsernameNotFoundException("Empresa não encontrada: " + email));
        return new EmpresaPrincipal(empresa);
    }
}
