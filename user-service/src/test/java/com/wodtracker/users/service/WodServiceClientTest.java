package com.wodtracker.users.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import com.wodtracker.users.exception.UpstreamServiceException;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class WodServiceClientTest {

    private static final String URL = "http://wod-service:8082/api/internal/users/7/data";

    private MockRestServiceServer server;
    private WodServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://wod-service:8082");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new WodServiceClient(builder.build());
    }

    @Test
    void deleteUserDataForwardsTheAdminToken() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer admin-token"))
                .andRespond(withNoContent());

        client.deleteUserData(7L, "admin-token");

        server.verify();
    }

    @Test
    void serverErrorIsReportedAsUpstreamFailure() {
        server.expect(requestTo(URL)).andRespond(withServerError());

        assertThatThrownBy(() -> client.deleteUserData(7L, "admin-token"))
                .isInstanceOf(UpstreamServiceException.class)
                .hasMessageContaining("no se ha eliminado");
    }

    @Test
    void rejectedTokenIsReportedAsUpstreamFailure() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> client.deleteUserData(7L, "admin-token"))
                .isInstanceOf(UpstreamServiceException.class);
    }

    @Test
    void unreachableServiceIsReportedAsUpstreamFailure() {
        server.expect(requestTo(URL)).andRespond(withException(new IOException("Connection refused")));

        assertThatThrownBy(() -> client.deleteUserData(7L, "admin-token"))
                .isInstanceOf(UpstreamServiceException.class);
    }
}
