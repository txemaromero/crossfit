package com.wodtracker.users.service;

import com.wodtracker.users.exception.UpstreamServiceException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Client of the internal API of wod-service ({@code /api/internal/**}, not reachable through Nginx). */
@Slf4j
@Component
@RequiredArgsConstructor
public class WodServiceClient {

    static final String DELETE_USER_DATA_PATH = "/api/internal/users/{userId}/data";

    private final RestClient wodServiceRestClient;

    /**
     * Deletes the results, benchmark results, PRs and proposals of a user. Idempotent: a user without data is not
     * an error.
     *
     * @throws UpstreamServiceException if wod-service cannot be reached or does not confirm the deletion
     */
    public void deleteUserData(Long userId, String bearerToken) {
        try {
            wodServiceRestClient.delete()
                    .uri(DELETE_USER_DATA_PATH, userId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException ex) {
            log.warn("wod-service could not delete the data of user {}: {}", userId, ex.getMessage());
            throw new UpstreamServiceException("No se han podido eliminar los datos de entrenamiento del usuario en "
                    + "wod-service, por lo que el usuario no se ha eliminado. Inténtalo de nuevo más tarde", ex);
        }
    }
}
