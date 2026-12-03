package br.com.gustavo.iam.acesso.adapter.in.web;

import br.com.gustavo.iam.acesso.application.ControleAcessoService;
import br.com.gustavo.iam.auditoria.application.AuditoriaService;
import br.com.gustavo.iam.auditoria.application.port.out.AuditoriaRepositoryPort;
import br.com.gustavo.iam.identidade.application.UsuarioService;
import br.com.gustavo.iam.identidade.application.port.in.UsuarioAutenticadoUseCase;
import br.com.gustavo.iam.identidade.application.port.out.UsuarioRepositoryPort;
import br.com.gustavo.iam.identidade.domain.Role;
import br.com.gustavo.iam.identidade.domain.StatusUsuario;
import br.com.gustavo.iam.identidade.domain.Usuario;
import br.com.gustavo.iam.shared.security.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AcessoController.class)
@Import({
        ControleAcessoService.class,
        UsuarioService.class,
        AuditoriaService.class,
        SecurityConfig.class
})
class AcessoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UsuarioRepositoryPort usuarioRepository;

    @MockitoBean
    private AuditoriaRepositoryPort auditoriaRepository;

    @MockitoBean
    private UsuarioAutenticadoUseCase usuarioAutenticadoUseCase;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private Usuario gustavo;
    private Usuario maria;
    private Usuario joao;
    private Usuario bruno;
    private Usuario paula;

    @BeforeEach
    void setUp() {
        gustavo = new Usuario(
                "Gustavo",
                "gustavo@email.com",
                Role.ADMIN,
                StatusUsuario.ATIVO);

        maria = new Usuario(
                "Maria",
                "maria@email.com",
                Role.GESTOR,
                StatusUsuario.ATIVO);

        joao = new Usuario(
                "João",
                "joao@email.com",
                Role.USER,
                StatusUsuario.ATIVO);

        bruno = new Usuario(
                "Bruno",
                "bruno@email.com",
                Role.ADMIN,
                StatusUsuario.BLOQUEADO);

        paula = new Usuario(
                "Paula",
                "paula@email.com",
                Role.ADMIN,
                StatusUsuario.PENDENTE);

        when(usuarioRepository.buscarPorEmail("gustavo@email.com"))
                .thenReturn(Optional.of(gustavo));

        when(usuarioRepository.buscarPorEmail("maria@email.com"))
                .thenReturn(Optional.of(maria));

        when(usuarioRepository.buscarPorEmail("joao@email.com"))
                .thenReturn(Optional.of(joao));

        when(usuarioRepository.buscarPorEmail("bruno@email.com"))
                .thenReturn(Optional.of(bruno));

        when(usuarioRepository.buscarPorEmail("paula@email.com"))
                .thenReturn(Optional.of(paula));

        when(usuarioRepository.buscarPorEmail("naoexiste@email.com"))
                .thenReturn(Optional.empty());

        when(usuarioAutenticadoUseCase.resolverUsuarioAutenticado())
                .thenReturn(gustavo);
    }

    private ResultActions verificarAcesso(
            String email,
            String permissao,
            Role role) throws Exception {

        String body = """
                {
                  "email": "%s",
                  "permissao": "%s"
                }
                """.formatted(email, permissao);

        return mockMvc.perform(post("/acessos/verificar")
                .with(jwt().authorities(
                        new SimpleGrantedAuthority("ROLE_" + role.name())))
                .contentType("application/json")
                .content(body));
    }

    @Test
    void devePermitirAcessoQuandoUsuarioTemPermissaoEStatusAtivo() throws Exception {
        verificarAcesso("gustavo@email.com", "DELETAR_USUARIO", Role.ADMIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario").value("Gustavo"))
                .andExpect(jsonPath("$.permissao").value("DELETAR_USUARIO"))
                .andExpect(jsonPath("$.acessoPermitido").value(true))
                .andExpect(jsonPath("$.motivo")
                        .value("Usuário possui permissão e status ativo"));
    }

    @Test
    void deveNegarAcessoQuandoUsuarioNaoTemPermissao() throws Exception {
        verificarAcesso("maria@email.com", "DELETAR_USUARIO", Role.ADMIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario").value("Maria"))
                .andExpect(jsonPath("$.permissao").value("DELETAR_USUARIO"))
                .andExpect(jsonPath("$.acessoPermitido").value(false))
                .andExpect(jsonPath("$.motivo")
                        .value("Usuário não possui a permissão solicitada"));
    }

    @Test
    void devePermitirUsuarioVisualizarProprioPerfil() throws Exception {
        when(usuarioAutenticadoUseCase.resolverUsuarioAutenticado())
                .thenReturn(joao);

        verificarAcesso("joao@email.com", "VER_PERFIL", Role.USER)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario").value("João"))
                .andExpect(jsonPath("$.permissao").value("VER_PERFIL"))
                .andExpect(jsonPath("$.acessoPermitido").value(true))
                .andExpect(jsonPath("$.motivo")
                        .value("Usuário possui permissão e status ativo"));
    }

    @Test
    void deveNegarAcessoQuandoUsuarioNaoExiste() throws Exception {
        verificarAcesso("naoexiste@email.com", "DELETAR_USUARIO", Role.ADMIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissao").value("DELETAR_USUARIO"))
                .andExpect(jsonPath("$.acessoPermitido").value(false))
                .andExpect(jsonPath("$.motivo").value("Usuário não encontrado"));
    }

    @Test
    void deveNegarAcessoQuandoUsuarioEstaBloqueado() throws Exception {
        verificarAcesso("bruno@email.com", "DELETAR_USUARIO", Role.ADMIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario").value("Bruno"))
                .andExpect(jsonPath("$.permissao").value("DELETAR_USUARIO"))
                .andExpect(jsonPath("$.acessoPermitido").value(false))
                .andExpect(jsonPath("$.motivo").value("Usuário bloqueado"));
    }

    @Test
    void deveNegarAcessoQuandoUsuarioEstaPendente() throws Exception {
        verificarAcesso("paula@email.com", "DELETAR_USUARIO", Role.ADMIN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario").value("Paula"))
                .andExpect(jsonPath("$.permissao").value("DELETAR_USUARIO"))
                .andExpect(jsonPath("$.acessoPermitido").value(false))
                .andExpect(jsonPath("$.motivo")
                        .value("Usuário pendente de ativação"));
    }

    @Test
    void deveRetornar400QuandoEmailForInvalido() throws Exception {
        verificarAcesso("email-invalido", "DELETAR_USUARIO", Role.ADMIN)
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400QuandoPermissaoNaoForInformada() throws Exception {
        String body = """
                {
                  "email": "gustavo@email.com"
                }
                """;

        mockMvc.perform(post("/acessos/verificar")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar400QuandoPermissaoForInvalida() throws Exception {
        verificarAcesso("gustavo@email.com", "INVALIDA", Role.ADMIN)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem")
                        .value("Valor inválido no JSON enviado."));
    }

    @Test
    void deveRetornar401QuandoNaoEstiverAutenticado() throws Exception {
        String body = """
                {
                  "email": "gustavo@email.com",
                  "permissao": "DELETAR_USUARIO"
                }
                """;

        mockMvc.perform(post("/acessos/verificar")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveNegarConsultaDeOutraIdentidadePorUser() throws Exception {
        when(usuarioAutenticadoUseCase.resolverUsuarioAutenticado())
                .thenReturn(joao);

        verificarAcesso("gustavo@email.com", "VER_PERFIL", Role.USER)
                .andExpect(status().isForbidden());
    }

    @Test
    void devePermitirGestorConsultarOutraIdentidade() throws Exception {
        when(usuarioAutenticadoUseCase.resolverUsuarioAutenticado())
                .thenReturn(maria);

        verificarAcesso("joao@email.com", "VER_PERFIL", Role.GESTOR)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acessoPermitido").value(true));
    }

    @Test
    void deveNegarRequisicaoDeUsuarioAutenticadoBloqueado() throws Exception {
        when(usuarioAutenticadoUseCase.resolverUsuarioAutenticado())
                .thenReturn(bruno);

        verificarAcesso("bruno@email.com", "DELETAR_USUARIO", Role.ADMIN)
                .andExpect(status().isForbidden());
    }

    @Test
    void deveNegarRequisicaoDeUsuarioAutenticadoPendente() throws Exception {
        when(usuarioAutenticadoUseCase.resolverUsuarioAutenticado())
                .thenReturn(paula);

        verificarAcesso("paula@email.com", "DELETAR_USUARIO", Role.ADMIN)
                .andExpect(status().isForbidden());
    }

    @Test
    void deveNegarRequisicaoDeIdentidadeNaoResolvida() throws Exception {
        when(usuarioAutenticadoUseCase.resolverUsuarioAutenticado())
                .thenReturn(null);

        verificarAcesso("gustavo@email.com", "VER_PERFIL", Role.ADMIN)
                .andExpect(status().isForbidden());
    }
}