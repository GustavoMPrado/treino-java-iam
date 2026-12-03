package br.com.gustavo.iam.acesso.adapter.in.web;

import br.com.gustavo.iam.acesso.adapter.in.web.dto.VerificarAcessoRequest;
import br.com.gustavo.iam.acesso.adapter.in.web.dto.VerificarAcessoResponse;
import br.com.gustavo.iam.acesso.application.ControleAcessoService;
import br.com.gustavo.iam.identidade.application.port.in.UsuarioAutenticadoUseCase;
import jakarta.validation.Valid;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AcessoController {

    private final ControleAcessoService controleAcessoService;
    private final UsuarioAutenticadoUseCase usuarioAutenticadoUseCase;

    public AcessoController(
            ControleAcessoService controleAcessoService,
            UsuarioAutenticadoUseCase usuarioAutenticadoUseCase) {
        this.controleAcessoService = controleAcessoService;
        this.usuarioAutenticadoUseCase = usuarioAutenticadoUseCase;
    }

    @PostMapping("/acessos/verificar")
    public VerificarAcessoResponse verificarAcesso(
            @Valid @RequestBody VerificarAcessoRequest request,
            Authentication authentication) {

        boolean podeConsultarOutros = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN")
                                || authority.getAuthority().equals("ROLE_GESTOR"));

        if (!podeConsultarOutros) {
            String emailAutenticado = usuarioAutenticadoUseCase
                    .resolverUsuarioAutenticado()
                    .getEmail();

            if (!emailAutenticado.equals(request.getEmail())) {
                throw new AccessDeniedException("Acesso negado");
            }
        }

        return controleAcessoService.verificarAcesso(request);
    }
}