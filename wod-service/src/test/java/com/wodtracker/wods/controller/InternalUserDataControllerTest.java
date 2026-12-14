package com.wodtracker.wods.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.wodtracker.wods.service.UserDataService;
import com.wodtracker.wods.support.TestJwt;
import com.wodtracker.wods.support.WebSecurityTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(InternalUserDataController.class)
@Import(WebSecurityTestConfig.class)
class InternalUserDataControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserDataService userDataService;

    @Test
    void adminDeletesUserData() throws Exception {
        mockMvc.perform(delete("/api/internal/users/5/data").with(TestJwt.admin(1)))
                .andExpect(status().isNoContent());
        verify(userDataService).deleteAllFor(5L);
    }

    @Test
    void athletesCannotDeleteData() throws Exception {
        mockMvc.perform(delete("/api/internal/users/5/data").with(TestJwt.user(5)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(userDataService);
    }

    @Test
    void anonymousCallsAreRejected() throws Exception {
        mockMvc.perform(delete("/api/internal/users/5/data")).andExpect(status().isUnauthorized());
        verifyNoInteractions(userDataService);
    }
}
