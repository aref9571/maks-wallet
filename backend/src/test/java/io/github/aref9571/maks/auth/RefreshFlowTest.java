package io.github.aref9571.maks.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.aref9571.maks.TestcontainersConfiguration;
import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = "maks.cookie.secure=true")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RefreshFlowTest {

    private static final String PASSWORD = "correct horse battery";
    private static final String CSRF_HEADER = "X-Requested-With";

    @Autowired private MockMvc mockMvc;

    @Test
    void loginSetsTheRefreshCookieWithEveryAttribute() throws Exception {
        String email = registerNewUser();

        MvcResult result = login(email).andExpect(status().isOk()).andReturn();

        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie)
                .startsWith("refresh_token=")
                .contains(
                        "Path=/api/auth",
                        "Max-Age=604800",
                        "HttpOnly",
                        "Secure",
                        "SameSite=Strict");
    }

    @Test
    void refreshReturnsANewAccessTokenAndRotatesTheCookie() throws Exception {
        String oldCookieValue = loginAndReadCookieValue(registerNewUser());

        MvcResult result =
                refresh(oldCookieValue)
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.accessToken").isNotEmpty())
                        .andReturn();

        String newCookieValue = result.getResponse().getCookie("refresh_token").getValue();
        assertThat(newCookieValue).isNotEqualTo(oldCookieValue);
    }

    @Test
    void theOldCookieNoLongerWorksAfterARefresh() throws Exception {
        String oldCookieValue = loginAndReadCookieValue(registerNewUser());
        refresh(oldCookieValue).andExpect(status().isOk());

        refresh(oldCookieValue)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void reusingARevokedTokenRevokesTheWholeFamily() throws Exception {
        String firstCookieValue = loginAndReadCookieValue(registerNewUser());
        MvcResult rotated = refresh(firstCookieValue).andExpect(status().isOk()).andReturn();
        String newestCookieValue = rotated.getResponse().getCookie("refresh_token").getValue();

        refresh(firstCookieValue).andExpect(status().isUnauthorized());

        refresh(newestCookieValue)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    void logoutRevokesTheFamilyAndExpiresTheCookie() throws Exception {
        String cookieValue = loginAndReadCookieValue(registerNewUser());

        MvcResult result =
                mockMvc.perform(
                                post("/api/auth/logout")
                                        .header(CSRF_HEADER, "maks")
                                        .cookie(new Cookie("refresh_token", cookieValue)))
                        .andExpect(status().isNoContent())
                        .andReturn();

        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE))
                .startsWith("refresh_token=;")
                .contains("Path=/api/auth", "Max-Age=0", "HttpOnly", "Secure", "SameSite=Strict");
        refresh(cookieValue).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutWithoutACookieStillExpiresTheCookie() throws Exception {
        MvcResult result =
                mockMvc.perform(post("/api/auth/logout").header(CSRF_HEADER, "maks"))
                        .andExpect(status().isNoContent())
                        .andReturn();

        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
    }

    @Test
    void refreshWithoutTheCsrfHeaderIsForbiddenAndKeepsTheToken() throws Exception {
        String cookieValue = loginAndReadCookieValue(registerNewUser());

        mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", cookieValue)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MISSING_CSRF_HEADER"));

        refresh(cookieValue).andExpect(status().isOk());
    }

    @Test
    void logoutWithoutTheCsrfHeaderIsForbiddenAndKeepsTheSession() throws Exception {
        String cookieValue = loginAndReadCookieValue(registerNewUser());

        mockMvc.perform(post("/api/auth/logout").cookie(new Cookie("refresh_token", cookieValue)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MISSING_CSRF_HEADER"));

        refresh(cookieValue).andExpect(status().isOk());
    }

    @Test
    void refreshWithoutACookieIsRejected() throws Exception {
        mockMvc.perform(post("/api/auth/refresh").header(CSRF_HEADER, "maks"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    private String loginAndReadCookieValue(String email) throws Exception {
        MvcResult result = login(email).andExpect(status().isOk()).andReturn();
        return result.getResponse().getCookie("refresh_token").getValue();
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

    private ResultActions login(String email) throws Exception {
        return mockMvc.perform(
                post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"email\":\"%s\",\"password\":\"%s\"}"
                                        .formatted(email, PASSWORD)));
    }
}
