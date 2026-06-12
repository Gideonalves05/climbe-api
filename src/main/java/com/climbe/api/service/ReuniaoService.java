package com.climbe.api.service;

import com.climbe.api.dto.ReuniaoRequest;
import com.climbe.api.dto.ReuniaoResponse;
import com.climbe.api.model.Empresa;
import com.climbe.api.model.Reuniao;
import com.climbe.api.model.Usuario;
import com.climbe.api.repository.EmpresaRepository;
import com.climbe.api.repository.ReuniaoRepository;
import com.climbe.api.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;

@Service
public class ReuniaoService {

    private static final Set<String> STATUS_VALIDOS = Set.of("AGENDADA", "REALIZADA", "CANCELADA");

    private final ReuniaoRepository reuniaoRepository;
    private final EmpresaRepository empresaRepository;
    private final UsuarioRepository usuarioRepository;

    public ReuniaoService(ReuniaoRepository reuniaoRepository, EmpresaRepository empresaRepository,
                          UsuarioRepository usuarioRepository) {
        this.reuniaoRepository = reuniaoRepository;
        this.empresaRepository = empresaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    public ReuniaoResponse criarReuniao(ReuniaoRequest req) {
        Empresa empresa = empresaRepository.findById(req.empresaId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Empresa não encontrada"));

        Reuniao reuniao = new Reuniao();
        reuniao.setEmpresa(empresa);
        reuniao.setTitulo(req.titulo());
        reuniao.setData(req.data());
        reuniao.setHora(req.hora());
        reuniao.setPresencial(req.presencial());
        reuniao.setLocal(req.local());
        reuniao.setPauta(req.pauta());
        reuniao.setStatus("AGENDADA");

        if (req.participantesIds() != null && !req.participantesIds().isEmpty()) {
            List<Usuario> participantes = usuarioRepository.findAllById(req.participantesIds());
            reuniao.setParticipantes(participantes);
        }

        return toResponse(reuniaoRepository.save(reuniao));
    }

    public ReuniaoResponse buscarPorId(Integer id) {
        return reuniaoRepository.findById(id)
            .map(this::toResponse)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reunião não encontrada"));
    }

    public List<ReuniaoResponse> listarPorEmpresa(Integer empresaId) {
        List<Reuniao> reunioes = empresaId != null
            ? reuniaoRepository.findByEmpresaIdOrderByDataDesc(empresaId)
            : reuniaoRepository.findAllByOrderByDataDesc();
        return reunioes.stream().map(this::toResponse).toList();
    }

    public ReuniaoResponse atualizarStatus(Integer id, String status) {
        if (!STATUS_VALIDOS.contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status inválido. Use: AGENDADA, REALIZADA ou CANCELADA");
        }
        Reuniao reuniao = reuniaoRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reunião não encontrada"));
        reuniao.setStatus(status);
        return toResponse(reuniaoRepository.save(reuniao));
    }

    private ReuniaoResponse toResponse(Reuniao r) {
        List<ReuniaoResponse.ParticipanteInfo> participantes = r.getParticipantes() == null ? List.of()
            : r.getParticipantes().stream()
                .map(u -> new ReuniaoResponse.ParticipanteInfo(u.getId(), u.getNomeCompleto()))
                .toList();

        return new ReuniaoResponse(
            r.getId(),
            r.getTitulo(),
            r.getEmpresa() != null ? r.getEmpresa().getId() : null,
            r.getEmpresa() != null ? r.getEmpresa().getNomeFantasia() : null,
            r.getData(),
            r.getHora(),
            r.getPresencial(),
            r.getLocal(),
            r.getPauta(),
            r.getStatus(),
            participantes
        );
    }
}
