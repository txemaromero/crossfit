package com.wodtracker.users.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.wodtracker.users.domain.Role;
import com.wodtracker.users.dto.CreateUserRequest;
import com.wodtracker.users.dto.PageResponse;
import com.wodtracker.users.dto.UpdateUserRequest;
import com.wodtracker.users.dto.UserResponse;
import com.wodtracker.users.exception.ConflictException;
import com.wodtracker.users.exception.UpstreamServiceException;
import com.wodtracker.users.service.UserAdminService;
import com.wodtracker.users.support.TestJwt;
import com.wodtracker.users.support.WebSecurityTestConfig;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(UserAdminController.class)
@Import(WebSecurityTestConfig.class)
class UserAdminControllerTest {

    private static final String USER_JSON = """
            {"email":"coach@box.es","password":"coach1234","name":"Coach","role":"ADMIN"}
            """;
    private static final String UPDATE_JSON = """
            {"name":"Coach","weight":80,"role":"USER"}
            """;
    private static final UserResponse COACH =
            new UserResponse(8L, "coach@box.es", "Coach", null, null, Role.ADMIN, true);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserAdminService userAdminService;

    static Stream<MockHttpServletRequestBuilder> adminEndpoints() {
        return Stream.of(
                get("/api/admin/users"),
                get("/api/admin/users/8"),
                post("/api/admin/users").contentType(MediaType.APPLICATION_JSON).content(USER_JSON),
                put("/api/admin/users/8").contentType(MediaType.APPLICATION_JSON).content(UPDATE_JSON),
                delete("/api/admin/users/8"));
    }

    @ParameterizedTest
    @MethodSource("adminEndpoints")
    void anonymousRequestsGet401(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request).andExpect(status().isUnauthorized());
        verifyNoInteractions(userAdminService);
    }

    @ParameterizedTest
    @MethodSource("adminEndpoints")
    void regularUsersGet403(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request.with(TestJwt.user(5)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Acceso denegado"))
                .andExpect(jsonPath("$.detail").value("No tienes permisos para realizar esta operación"));
        verifyNoInteractions(userAdminService);
    }

    @Test
    void listPassesQueryAndPagination() throws Exception {
        when(userAdminService.list(eq("ana"), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(COACH), 1, 5, 6, 2, false, true));

        mockMvc.perform(get("/api/admin/users").with(TestJwt.admin(1))
                        .param("q", "ana").param("page", "1").param("size", "5").param("sort", "email,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("coach@box.es"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.last").value(true));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(userAdminService).list(eq("ana"), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(5);
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "email"));
    }

    @Test
    void listDefaultsToSortByName() throws Exception {
        when(userAdminService.list(isNull(), any(Pageable.class)))
                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0, true, true));

        mockMvc.perform(get("/api/admin/users").with(TestJwt.admin(1))).andExpect(status().isOk());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(userAdminService).list(isNull(), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by("name"));
    }

    @Test
    void getById() throws Exception {
        when(userAdminService.get(8L)).thenReturn(COACH);

        mockMvc.perform(get("/api/admin/users/8").with(TestJwt.admin(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Coach"));
    }

    @Test
    void nonNumericIdReturns400() throws Exception {
        mockMvc.perform(get("/api/admin/users/abc").with(TestJwt.admin(1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El parámetro 'id' tiene un valor no válido"));
    }

    @Test
    void createReturns201WithLocation() throws Exception {
        when(userAdminService.create(any(CreateUserRequest.class))).thenReturn(COACH);

        mockMvc.perform(post("/api/admin/users").with(TestJwt.admin(1))
                        .contentType(MediaType.APPLICATION_JSON).content(USER_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/api/admin/users/8"))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void createWithUnknownRoleListsAllowedValues() throws Exception {
        mockMvc.perform(post("/api/admin/users").with(TestJwt.admin(1)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"coach@box.es","password":"coach1234","name":"Coach","role":"ROOT"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.role").value("Valor no válido. Valores permitidos: USER, ADMIN"));
    }

    @Test
    void createRequiresRole() throws Exception {
        mockMvc.perform(post("/api/admin/users").with(TestJwt.admin(1)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"coach@box.es","password":"coach1234","name":"Coach"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.role").value("El rol es obligatorio"));
    }

    @Test
    void updatePassesCurrentAdminId() throws Exception {
        when(userAdminService.update(eq(8L), any(UpdateUserRequest.class), eq(1L))).thenReturn(COACH);

        mockMvc.perform(put("/api/admin/users/8").with(TestJwt.admin(1))
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE_JSON))
                .andExpect(status().isOk());
        verify(userAdminService).update(8L, new UpdateUserRequest("Coach", 80.0, null, Role.USER), 1L);
    }

    @Test
    void updateConflictReturns409() throws Exception {
        when(userAdminService.update(eq(1L), any(UpdateUserRequest.class), eq(1L)))
                .thenThrow(new ConflictException("No puedes quitarte a ti mismo el rol de administrador"));

        mockMvc.perform(put("/api/admin/users/1").with(TestJwt.admin(1))
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflicto"));
    }

    @Test
    void deleteForwardsTheAdminToken() throws Exception {
        mockMvc.perform(delete("/api/admin/users/8").with(TestJwt.admin(1)))
                .andExpect(status().isNoContent());
        verify(userAdminService).delete(8L, 1L, TestJwt.TOKEN_VALUE);
    }

    @Test
    void deleteReturns502WhenWodServiceFails() throws Exception {
        doThrow(new UpstreamServiceException("No se han podido eliminar los datos", null))
                .when(userAdminService).delete(8L, 1L, TestJwt.TOKEN_VALUE);

        mockMvc.perform(delete("/api/admin/users/8").with(TestJwt.admin(1)))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.title").value("Error de comunicación entre servicios"));
    }
}
