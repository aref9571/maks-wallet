package io.github.aref9571.maks.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(RoleProbeController.class)
@Import({SecurityConfig.class, JwtConfig.class})
@EnableConfigurationProperties(JwtProperties.class)
@TestPropertySource(
        properties = {
            "maks.jwt.secret=" + RoleAuthorizationTest.SECRET,
            "maks.jwt.issuer=maks-api",
            "maks.jwt.access-token-lifetime=15m"
        })
class RoleAuthorizationTest {

    static final String SECRET = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @Autowired private MockMvc mockMvc;

    @Autowired private JwtEncoder jwtEncoder;

    @Test
    void anonymousIsRefusedOnAdminPath() throws Exception {
        mockMvc.perform(get("/api/admin/test")).andExpect(status().isUnauthorized());
    }

    @Test
    void userIsAllowedOnCustomerPath() throws Exception {
        mockMvc.perform(get("/api/test").header("Authorization", "Bearer " + tokenWithRole("USER")))
                .andExpect(status().isOk());
    }

    @Test
    void userIsRefusedOnAdminPath() throws Exception {
        mockMvc.perform(
                        get("/api/admin/test")
                                .header("Authorization", "Bearer " + tokenWithRole("USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminIsAllowedOnAdminPath() throws Exception {
        mockMvc.perform(
                        get("/api/admin/test")
                                .header("Authorization", "Bearer " + tokenWithRole("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void adminIsRefusedOnCustomerPath() throws Exception {
        mockMvc.perform(
                        get("/api/test")
                                .header("Authorization", "Bearer " + tokenWithRole("ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousIsRefusedOnCustomerPath() throws Exception {
        mockMvc.perform(get("/api/test")).andExpect(status().isUnauthorized());
    }

    @Test
    void anonymousGetsProblemDetailsOnAdminPath() throws Exception {
        mockMvc.perform(get("/api/admin/test"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void userGetsProblemDetailsOnAdminPath() throws Exception {
        mockMvc.perform(
                        get("/api/admin/test")
                                .header("Authorization", "Bearer " + tokenWithRole("USER")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    private String tokenWithRole(String role) {
        Instant now = Instant.now();
        JwtClaimsSet claims =
                JwtClaimsSet.builder()
                        .issuer("maks-api")
                        .subject(UUID.randomUUID().toString())
                        .claim("roles", List.of(role))
                        .issuedAt(now)
                        .expiresAt(now.plusSeconds(900))
                        .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
