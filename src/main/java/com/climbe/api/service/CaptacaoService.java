package com.climbe.api.service;

import com.climbe.api.dto.CaptacaoLeadRequest;
import com.climbe.api.dto.EmpresaResponse;
import com.climbe.api.model.Empresa;
import com.climbe.api.model.StatusEmpresa;
import com.climbe.api.repository.EmpresaRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CaptacaoService {

    private final EmpresaRepository empresaRepository;

    public CaptacaoService(EmpresaRepository empresaRepository) {
        this.empresaRepository = empresaRepository;
    }

    public EmpresaResponse registrarLead(CaptacaoLeadRequest req) {
        Empresa empresa = new Empresa();
        empresa.setNomeFantasia(req.nomeFantasia());
        empresa.setRazaoSocial(req.razaoSocial());
        empresa.setEmail(req.email());
        empresa.setRepresentanteNome(req.contato());
        empresa.setStatus(StatusEmpresa.LEAD);
        Empresa salva = empresaRepository.save(empresa);
        return toResponse(salva);
    }

    public List<EmpresaResponse> listarLeads() {
        return empresaRepository.findByStatus(StatusEmpresa.LEAD).stream()
            .map(this::toResponse)
            .toList();
    }

    private EmpresaResponse toResponse(Empresa e) {
        return new EmpresaResponse(
            e.getId(),
            e.getRazaoSocial(),
            e.getNomeFantasia(),
            e.getEmail(),
            e.getRepresentanteNome(),
            e.getStatus()
        );
    }
}
