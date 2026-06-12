package com.climbe.api.security;

import com.climbe.api.model.Usuario;
import com.climbe.api.repository.UsuarioRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service("usuarioDetailsService")
@Primary
public class UsuarioDetailsService implements UserDetailsService {

    private static final Set<String> CARGOS_ADMIN = Set.of("ADM", "CEO", "CMO", "CSO");

    private final UsuarioRepository usuarioRepository;

    public UsuarioDetailsService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Usuario usuario = usuarioRepository.findByEmail(email)
            .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado: " + email));

        List<GrantedAuthority> authorities = new ArrayList<>();

        String nomeCargo = usuario.getCargo() != null ? usuario.getCargo().getNomeCargo() : "";
        String role = CARGOS_ADMIN.contains(nomeCargo) ? "ROLE_ADMIN" : "ROLE_FUNCIONARIO";
        authorities.add(new SimpleGrantedAuthority(role));

        if (usuario.getPermissoes() != null) {
            usuario.getPermissoes().forEach(p ->
                authorities.add(new SimpleGrantedAuthority(p.getDescricao())));
        }

        return new UsuarioPrincipal(usuario, authorities);
    }
}
