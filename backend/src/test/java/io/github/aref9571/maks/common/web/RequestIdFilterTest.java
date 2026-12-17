package io.github.aref9571.maks.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.FilterChain;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

    private static final String HEADER = "X-Request-Id";

    private final RequestIdFilter filter = new RequestIdFilter();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void createsAnIdWhenTheRequestHasNone() throws Exception {
        filter.doFilter(request, response, new MockFilterChain());

        assertThat(UUID.fromString(response.getHeader(HEADER))).isNotNull();
    }

    @Test
    void keepsAValidIncomingId() throws Exception {
        String incoming = "6b1f0000-0000-0000-0000-000000000001";
        request.addHeader(HEADER, incoming);

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(HEADER)).isEqualTo(incoming);
    }

    @Test
    void replacesAnIncomingIdThatIsNotAUuid() throws Exception {
        String forged = "abc 2026-12-17 INFO admin logged in";
        request.addHeader(HEADER, forged);

        filter.doFilter(request, response, new MockFilterChain());

        String used = response.getHeader(HEADER);
        assertThat(used).isNotEqualTo(forged);
        assertThat(UUID.fromString(used)).isNotNull();
    }

    @Test
    void putsTheIdInTheMdcWhileTheRequestRunsAndClearsItAfterwards() throws Exception {
        AtomicReference<String> seenInside = new AtomicReference<>();
        FilterChain chain = (req, res) -> seenInside.set(MDC.get("requestId"));

        filter.doFilter(request, response, chain);

        assertThat(seenInside.get()).isEqualTo(response.getHeader(HEADER));
        assertThat(MDC.get("requestId")).isNull();
    }

    @Test
    void clearsTheMdcEvenWhenTheRequestFails() {
        FilterChain failingChain =
                (req, res) -> {
                    throw new IllegalStateException("boom");
                };

        assertThatThrownBy(() -> filter.doFilter(request, response, failingChain))
                .isInstanceOf(IllegalStateException.class);

        assertThat(MDC.get("requestId")).isNull();
    }
}
