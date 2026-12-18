package io.github.aref9571.maks.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aref9571.maks.TestcontainersConfiguration;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, AuthFlowTest.ControlledClockConfig.class})
class AuthFlowTest {

    private static final String PASSWORD = "correct horse battery";
    private static final String CSRF_HEADER = "X-Requested-With";
    private static final String REQUEST_ID_HEADER = "X-Request-Id";

    @TestConfiguration
    static class ControlledClockConfig {

        @Bean
        @Primary
        MutableClock controlledClock() {
            return new MutableClock(Instant.now().truncatedTo(ChronoUnit.SECONDS));
        }
    }

    static class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Autowired private MockMvc mockMvc;

    @Autowired private MutableClock clock;

    @Test
    void fullAuthenticationFlowFromRegistrationToLogout() throws Exception {
        String email = registerNewUser();

        MvcResult login =
                login(email, PASSWORD)
                        .andExpect(status().isOk())
                        .andExpect(header().exists(REQUEST_ID_HEADER))
                        .andReturn();
        String accessToken =
                JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
        String firstCookie = login.getResponse().getCookie("refresh_token").getValue();

        mockMvc.perform(
                        get("/api/users/me")
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));

        MvcResult refreshed = refresh(firstCookie).andExpect(status().isOk()).andReturn();
        String secondCookie = refreshed.getResponse().getCookie("refresh_token").getValue();

        mockMvc.perform(
                        post("/api/auth/logout")
                                .header(CSRF_HEADER, "maks")
                                .cookie(new Cookie("refresh_token", secondCookie)))
                .andExpect(status().isNoContent());

        refresh(secondCookie)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"))
                .andExpect(header().exists(REQUEST_ID_HEADER));
    }

    @Test
    void accountLocksAfterFiveWrongPasswordsAndUnlocksAfterFifteenMinutes() throws Exception {
        String email = registerNewUser();
        Instant lockedUntil = clock.instant().plus(Duration.ofMinutes(15));

        for (int i = 0; i < 5; i++) {
            login(email, "wrong password here")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }

        login(email, PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"))
                .andExpect(jsonPath("$.lockedUntil").value(lockedUntil.toString()))
                .andExpect(header().exists(REQUEST_ID_HEADER));

        clock.advance(Duration.ofMinutes(15).minusSeconds(1));
        login(email, PASSWORD).andExpect(status().isTooManyRequests());

        clock.advance(Duration.ofSeconds(1));
        login(email, PASSWORD).andExpect(status().isOk());
    }

    private ResultActions refresh(String cookieValue) throws Exception {
        return mockMvc.perform(
                post("/api/auth/refresh")
                        .header(CSRF_HEADER, "maks")
                        .cookie(new Cookie("refresh_token", cookieValue)));
    }

    private String registerNewUser() throws Exception {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        mockMvc.perform(
                        post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"email\":\"%s\",\"fullName\":\"Anna Smith\",\"password\":\"%s\"}"
                                                .formatted(email, PASSWORD)))
                .andExpect(status().isCreated());
        return email;
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(
                post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"email\":\"%s\",\"password\":\"%s\"}"
                                        .formatted(email, password)));
    }
}
