package com.climbe.api.seed;

import com.climbe.api.model.Cargo;
import com.climbe.api.model.Usuario;
import com.climbe.api.repository.CargoRepository;
import com.climbe.api.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner {

    @Value("${admin1.email:admin1@climbe.com}")
    private String admin1Email;

    @Value("${admin1.nome:Admin 1}")
    private String admin1Nome;

    @Value("${admin1.senha:admin123}")
    private String admin1Senha;

    @Value("${admin2.email:admin2@climbe.com}")
    private String admin2Email;

    @Value("${admin2.nome:Admin 2}")
    private String admin2Nome;

    @Value("${admin2.senha:admin123}")
    private String admin2Senha;

    private final UsuarioRepository usuarioRepository;
    private final CargoRepository cargoRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(UsuarioRepository usuarioRepository, CargoRepository cargoRepository,
                      PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.cargoRepository = cargoRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        Cargo cargoAdm = cargoRepository.findByNomeCargo("ADM").orElseGet(() -> {
            Cargo c = new Cargo();
            c.setNomeCargo("ADM");
            return cargoRepository.save(c);
        });

        criarAdminSeNaoExistir(admin1Email, admin1Nome, admin1Senha, cargoAdm);
        criarAdminSeNaoExistir(admin2Email, admin2Nome, admin2Senha, cargoAdm);
    }

    private void criarAdminSeNaoExistir(String email, String nome, String senha, Cargo cargo) {
        if (usuarioRepository.findByEmail(email).isEmpty()) {
            Usuario u = new Usuario();
            u.setEmail(email);
            u.setNomeCompleto(nome);
            u.setSenhaHash(passwordEncoder.encode(senha));
            u.setCargo(cargo);
            u.setSituacao("ATIVO");
            usuarioRepository.save(u);
        }
    }
}
