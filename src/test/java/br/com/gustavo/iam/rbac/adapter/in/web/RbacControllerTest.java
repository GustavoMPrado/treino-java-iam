package br.com.gustavo.iam.rbac.adapter.in.web;

import br.com.gustavo.iam.identidade.application.port.in.UsuarioAutenticadoUseCase;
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

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RbacController.class)
@Import(SecurityConfig.class)
class RbacControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private UsuarioAutenticadoUseCase usuarioAutenticadoUseCase;

    @BeforeEach
    void setUp() {
        Usuario gestor = new Usuario(
                "Maria",
                "maria@email.com",
                Role.GESTOR,
                StatusUsuario.ATIVO);

        when(usuarioAutenticadoUseCase.resolverUsuarioAutenticado())
                .thenReturn(gestor);
    }

    @Test
    void deveListarRoles() throws Exception {
        mockMvc.perform(get("/rbac/roles")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_GESTOR")
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].nome", containsInAnyOrder(
                        "ADMIN",
                        "GESTOR",
                        "USER")));
    }

    @Test
    void deveListarPermissoes() throws Exception {
        mockMvc.perform(get("/rbac/permissoes")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_GESTOR")
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[*]", containsInAnyOrder(
                        "CRIAR_USUARIO",
                        "DELETAR_USUARIO",
                        "VER_RELATORIO",
                        "APROVAR_ACESSO",
                        "VER_PERFIL")));
    }

    @Test
    void deveListarRolesComSuasPermissoes() throws Exception {
        mockMvc.perform(get("/rbac/roles")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_GESTOR")
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").value("ADMIN"))
                .andExpect(jsonPath("$[0].permissoes", hasSize(5)))
                .andExpect(jsonPath("$[0].permissoes", containsInAnyOrder(
                        "CRIAR_USUARIO",
                        "DELETAR_USUARIO",
                        "VER_RELATORIO",
                        "APROVAR_ACESSO",
                        "VER_PERFIL")))
                .andExpect(jsonPath("$[2].nome").value("USER"))
                .andExpect(jsonPath("$[2].permissoes", hasSize(1)))
                .andExpect(jsonPath("$[2].permissoes", containsInAnyOrder(
                        "VER_PERFIL")));
    }

    @Test
    void deveRetornar403QuandoUsuarioNaoTemRolePermitida() throws Exception {
        mockMvc.perform(get("/rbac/roles")
                        .with(jwt().authorities(
                                new SimpleGrantedAuthority("ROLE_USER")
                        )))
                .andExpect(status().isForbidden());
    }
}
